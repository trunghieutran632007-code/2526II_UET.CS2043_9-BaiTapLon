package uet.cs2043_9.group17.server.service;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.AutoBidConfig;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.observer.Observer;
import uet.cs2043_9.group17.server.dao.AuctionDAO;
import uet.cs2043_9.group17.server.dao.AutoBidConfigDAO;
import uet.cs2043_9.group17.server.dao.BidDAO;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Engine xử lý Auto-bid (proxy bidding) xuyên các phiên đấu giá.
 * <p>
 * Hoạt động như một {@link Observer} đăng ký vào mọi {@link Auction} được
 * {@code AuctionRegistry} cache. Mỗi khi phiên thay đổi (bid mới, phiên bắt đầu,
 * gia hạn...) hoặc có người lưu cấu hình mới, engine tính lại kết quả giữa các
 * {@link AutoBidConfig} của phiên — xem thuật toán ở {@link #resolve(Auction)}:
 * người có {@code maxBid} cao nhất thắng (hoà thì ai đăng ký trước thắng) với giá
 * {@code min(maxBid của họ, maxBid cao nhì + increment của họ)}.
 * </p>
 * <p>
 * <b>Thread safety:</b> callback Observer chỉ xếp một lượt tính lên executor riêng
 * (không đặt giá ngay trong frame của {@code placeBid}). Nhiều trigger dồn dập được
 * gộp thành một lượt nhưng không bao giờ bị bỏ sót — xem {@link #requestEvaluation}.
 * Việc quyết định + đặt giá chạy trong {@code synchronized (auction)} nên nguyên tử
 * so với bid thủ công; ghi DB làm sau, ngoài lock.
 * </p>
 */
public class AutoBidManager implements Observer {

    private static final Logger LOG = Logger.getLogger(AutoBidManager.class.getName());

    private final AutoBidConfigDAO autoBidDAO;
    private final AuctionDAO auctionDAO;
    private final BidDAO bidDAO;

    /** Cache config theo auctionId; tránh hit DB mỗi lần Observer callback. */
    private final Map<String, List<AutoBidConfig>> cache = new ConcurrentHashMap<>();

    /** Cờ "đã có một lượt tính đang chờ trong hàng đợi" theo từng phiên. */
    private final Map<String, AtomicBoolean> queued = new ConcurrentHashMap<>();

    /** Số lượt tính đã xếp hàng mà chưa chạy xong — dùng cho {@link #awaitIdle}. */
    private final AtomicInteger pending = new AtomicInteger();

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "autobid-engine");
        t.setDaemon(true);
        return t;
    });

    /**
     * Khởi tạo engine Auto-bid với các DAO cần thiết.
     * <p>
     * Engine tự quản lý executor 1 thread riêng để chạy {@link #resolve}
     * ngoài frame của Observer callback. Caller chỉ cần inject 3 DAO và đăng ký
     * engine làm Observer qua {@code AuctionRegistry}.
     * </p>
     *
     * @param autoBidDAO DAO để load/lưu/xoá cấu hình Auto-bid
     * @param auctionDAO DAO phiên — cập nhật giá hiện tại, người dẫn đầu, endTime
     *                   sau mỗi lần engine đặt giá thành công
     * @param bidDAO     DAO lịch sử bid — insert lượt bid mới, mark các lượt bị outbid
     */
    public AutoBidManager(AutoBidConfigDAO autoBidDAO, AuctionDAO auctionDAO, BidDAO bidDAO) {
        this.autoBidDAO = autoBidDAO;
        this.auctionDAO = auctionDAO;
        this.bidDAO = bidDAO;
    }

    /**
     * Đăng ký mới hoặc cập nhật cấu hình Auto-bid rồi tính lại ngay cho phiên.
     * Gọi từ REST endpoint.
     * <p>
     * Trước đây lưu xong không kích hoạt gì — cấu hình chỉ có tác dụng khi người khác
     * bid tiếp. Giờ nó có hiệu lực ngay, giống như đặt một proxy bid.
     * </p>
     *
     * @param auction phiên (instance trong registry) mà cấu hình áp dụng
     * @param config  cấu hình cần lưu (UPSERT theo bidder)
     * @return {@code true} nếu lưu DB thành công
     */
    public boolean saveConfig(Auction auction, AutoBidConfig config) {
        String auctionId = auction.getAuctionId();
        boolean ok = autoBidDAO.upsert(auctionId, config);
        if (ok) {
            cache.remove(auctionId);
            requestEvaluation(auction);
        }
        return ok;
    }

    /** Hủy cấu hình Auto-bid của một Bidder cho một phiên. */
    public boolean cancelConfig(String auctionId, String bidderId) {
        boolean ok = autoBidDAO.delete(auctionId, bidderId);
        if (ok) cache.remove(auctionId);
        return ok;
    }

    /** Cho phép admin/test query trạng thái — tùy chọn. */
    public List<AutoBidConfig> getActiveConfigs(String auctionId) {
        return new ArrayList<>(loadConfigs(auctionId));
    }

    /**
     * Callback của pattern Observer — được {@link Auction#notifyObservers()}
     * gọi sau mỗi thay đổi của phiên (đặt giá mới, bắt đầu, gia hạn, đóng...).
     *
     * @param a Auction vừa phát sinh thay đổi
     */
    @Override
    public void update(Auction a) {
        requestEvaluation(a);
    }

    /**
     * Xếp một lượt tính auto-bid cho phiên {@code a} lên executor riêng.
     * <p>
     * Nếu phiên đã có một lượt đang chờ thì không xếp thêm (lượt đó sẽ đọc trạng
     * thái mới nhất). Cờ chờ được hạ ngay <i>trước</i> khi lượt tính bắt đầu, nên
     * mọi thay đổi xảy ra trong lúc đang tính — kể cả bid do chính engine đặt —
     * đều xếp thêm một lượt nữa.
     * </p>
     * <p>
     * Đây là chỗ sửa lỗi cũ: trước đây cờ {@code busy} được giữ suốt lúc tính và
     * callback trong lúc đó bị bỏ luôn, nên sau lượt auto-bid đầu tiên không còn
     * gì kích hoạt lại → các auto-bidder không bao giờ thực sự đấu nhau (giá chốt
     * quá thấp, có khi sai người thắng).
     * </p>
     *
     * @param a phiên cần tính lại; bỏ qua nếu không ở trạng thái {@code RUNNING}
     */
    public void requestEvaluation(Auction a) {
        if (a == null || a.getStatus() != AuctionStatus.RUNNING) return;
        String aid = a.getAuctionId();
        AtomicBoolean flag = queued.computeIfAbsent(aid, k -> new AtomicBoolean(false));
        if (!flag.compareAndSet(false, true)) return;

        pending.incrementAndGet();
        try {
            executor.submit(() -> {
                flag.set(false);
                try {
                    resolve(a);
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "AutoBid error on " + aid, e);
                } finally {
                    pending.decrementAndGet();
                }
            });
        } catch (Exception e) {
            flag.set(false);
            pending.decrementAndGet();
            LOG.log(Level.WARNING, "Submit auto-bid task failed", e);
        }
    }

    /**
     * Một lượt proxy bidding cho phiên {@code a}.
     * <p>
     * Thay vì để các auto-bidder "đấu" nhau từng bước {@code increment} (có thể sinh
     * hàng nghìn bid và lượt ghi DB), engine tính thẳng kết quả cuối cùng:
     * </p>
     * <ol>
     *   <li>Xếp hạng các config còn đặt được ({@code maxBid} &gt; giá hiện tại) theo
     *       {@link #priorityComparator()}: maxBid giảm dần, hoà thì ai đăng ký trước.</li>
     *   <li>Người đứng đầu ({@code top}) sẽ dẫn đầu; đối thủ mạnh nhất
     *       ({@code runnerUp}) đẩy giá lên đúng {@code maxBid} của họ.</li>
     *   <li>Giá cuối = {@code min(top.maxBid, runnerUp.maxBid + top.increment)}; nếu
     *       không có runnerUp thì {@code min(top.maxBid, giá hiện tại + top.increment)}.</li>
     * </ol>
     * <p>
     * Mỗi lượt đặt tối đa 2 bid: bid của runnerUp ở mức maxBid (để lịch sử, biểu đồ
     * và OUTBID_NOTICE phản ánh đúng) rồi bid của top ở giá cuối. Nếu hoà maxBid thì
     * bỏ bid của runnerUp để người đăng ký trước giữ phiên ở đúng mức đó.
     * </p>
     */
    private void resolve(Auction a) {
        if (a.getStatus() != AuctionStatus.RUNNING) return;
        String aid = a.getAuctionId();
        List<AutoBidConfig> configs = loadConfigs(aid);   // có thể chạm DB → làm ngoài lock
        if (configs.isEmpty()) return;

        List<BidTransaction> placed = new ArrayList<>();
        AuctionStatus statusAfter;
        LocalDateTime endTimeAfter;
        synchronized (a) {
            if (a.getStatus() != AuctionStatus.RUNNING) return;
            double price = a.getCurrentPrice();
            Bidder leader = a.getCurrentLeader();
            String leaderId = leader != null ? leader.getId() : null;

            List<AutoBidConfig> ranked = rank(configs, price);
            if (ranked.isEmpty()) return;
            AutoBidConfig top = ranked.get(0);
            AutoBidConfig runnerUp = ranked.size() > 1 ? ranked.get(1) : null;
            boolean topLeads = top.getBidder().getId().equals(leaderId);
            if (topLeads && runnerUp == null) return;   // không còn ai vượt nổi người dẫn đầu

            double contested = runnerUp != null ? runnerUp.getMaxBid() : price;
            double target = Math.min(top.getMaxBid(), contested + top.getIncrement());

            if (runnerUp != null && runnerUp.getMaxBid() < target) {
                a.tryPlaceBid(runnerUp.getBidder(), runnerUp.getMaxBid(), true).ifPresent(placed::add);
            }
            a.tryPlaceBid(top.getBidder(), target, true).ifPresent(placed::add);
            statusAfter = a.getStatus();
            endTimeAfter = a.getEndTime();
        }
        persist(aid, placed, statusAfter, endTimeAfter);
    }

    /**
     * Các config còn khả năng đặt giá (giá trị hữu hạn, {@code increment} &gt; 0,
     * {@code maxBid} &gt; giá hiện tại), xếp theo {@link #priorityComparator()};
     * mỗi bidder chỉ giữ config tốt nhất (bảng không có UNIQUE (auctionId, bidderId)).
     */
    private static List<AutoBidConfig> rank(List<AutoBidConfig> configs, double price) {
        Map<String, AutoBidConfig> bestPerBidder = new LinkedHashMap<>();
        configs.stream()
                .filter(c -> c.getBidder() != null
                        && Double.isFinite(c.getMaxBid()) && Double.isFinite(c.getIncrement())
                        && c.getIncrement() > 0 && c.getMaxBid() > price)
                .sorted(priorityComparator())
                .forEach(c -> bestPerBidder.putIfAbsent(c.getBidder().getId(), c));
        return new ArrayList<>(bestPerBidder.values());
    }

    /**
     * Ghi các bid engine vừa đặt xuống DB theo đúng thứ tự đặt (giống flow ở BidApi).
     * Giá/leader lấy từ chính bid cuối cùng của lượt này, không đọc lại từ Auction —
     * lúc này lock đã nhả, giá trong RAM có thể đã thuộc về một bid khác.
     */
    private void persist(String aid, List<BidTransaction> placed,
                         AuctionStatus status, LocalDateTime endTime) {
        if (placed.isEmpty()) return;
        for (BidTransaction bt : placed) {
            bidDAO.insert(aid, bt);
            bidDAO.markOutbid(aid, bt.getAmount());
            LOG.log(Level.INFO, "[AutoBid] {0} đã đặt {1} cho phiên {2}",
                    new Object[]{bt.getBidder().getUsername(), bt.getAmount(), aid});
        }
        BidTransaction last = placed.get(placed.size() - 1);
        auctionDAO.updatePriceAndLeader(aid, last.getAmount(), last.getBidder().getId(), status);
        auctionDAO.updateEndTime(aid, endTime);
    }

    private List<AutoBidConfig> loadConfigs(String auctionId) {
        return cache.computeIfAbsent(auctionId, autoBidDAO::findByAuctionId);
    }

    /**
     * Dừng executor nội bộ để JVM có thể thoát sạch.
     * <p>
     * Được gọi từ shutdown hook trong {@code ServerMain}. Sau khi gọi,
     * mọi callback Observer mới sẽ vẫn được nhận nhưng task submit sẽ
     * bị {@link java.util.concurrent.RejectedExecutionException} (im lặng do
     * bắt trong {@link #requestEvaluation}). Không drain task đang chờ — cho phép
     * kết thúc nhanh.
     * </p>
     */
    public void shutdown() {
        executor.shutdown();
    }

    /**
     * Chờ tới khi mọi lượt tính đã xếp hàng — kể cả các lượt phát sinh thêm trong
     * lúc chờ — chạy xong. Chỉ dùng cho test.
     *
     * @param timeoutMillis thời gian chờ tối đa
     * @return {@code true} nếu engine đã rảnh trước khi hết thời gian
     */
    boolean awaitIdle(long timeoutMillis) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (pending.get() > 0) {
            if (System.currentTimeMillis() > deadline) return false;
            Thread.sleep(5);
        }
        return true;
    }

    /** Thứ tự ưu tiên: maxBid cao hơn trước; hoà thì ai đăng ký trước đứng trước. */
    static Comparator<AutoBidConfig> priorityComparator() {
        return Comparator.<AutoBidConfig>comparingDouble(AutoBidConfig::getMaxBid).reversed()
                .thenComparing(AutoBidConfig::getRegisteredAt);
    }
}
