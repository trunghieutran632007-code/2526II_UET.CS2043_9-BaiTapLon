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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Engine xử lý Auto-bid xuyên các phiên đấu giá.
 * <p>
 * Hoạt động như một {@link Observer} đăng ký vào mọi {@link Auction} được
 * {@code AuctionRegistry} cache. Sau mỗi lần {@link Auction#notifyObservers()},
 * engine sẽ:
 * </p>
 * <ol>
 *   <li>Đọc các {@link AutoBidConfig} đang hoạt động cho phiên đó.</li>
 *   <li>Loại bỏ config của người đang dẫn đầu (họ đang thắng, không cần bid).</li>
 *   <li>Chọn config có {@code maxBid} lớn nhất và {@code maxBid > currentPrice}.</li>
 *   <li>Tính số tiền bid tiếp = {@code currentPrice + increment} (cap bởi {@code maxBid}).</li>
 *   <li>Gọi {@link Auction#placeBid(Bidder, double, boolean)} với cờ
 *       {@code isAutoBid = true}.</li>
 * </ol>
 * <p>
 * Vì {@code placeBid} sẽ tự {@link Auction#notifyObservers()}, mỗi lần engine
 * bid sẽ trigger một vòng quan sát mới — kết quả là 2 (hoặc nhiều) auto-bidder
 * sẽ "đấu" nhau cho đến khi mọi người trừ một (hoặc người dẫn đầu) đã chạm
 * {@code maxBid}.
 * </p>
 * <p>
 * <b>Thread safety:</b> Observer callback chạy đồng bộ trong synchronized block
 * của {@code placeBid}, nên reentrant từ cùng thread là OK (Java synchronized
 * is reentrant). Tuy nhiên để tránh đệ quy sâu khi nhiều auto-bidder cạnh tranh,
 * thực thi {@code placeBid} engine-side qua executor riêng — Observer callback
 * chỉ submit task, không tự bid trong cùng frame.
 * </p>
 */
public class AutoBidManager implements Observer {

    private static final Logger LOG = Logger.getLogger(AutoBidManager.class.getName());

    private final AutoBidConfigDAO autoBidDAO;
    private final AuctionDAO auctionDAO;
    private final BidDAO bidDAO;

    /** Cache config theo auctionId; tránh hit DB mỗi lần Observer callback. */
    private final Map<String, List<AutoBidConfig>> cache = new ConcurrentHashMap<>();

    /** Cờ chống đệ quy: tránh trigger thêm trong khi engine đang đặt giá. */
    private final Map<String, AtomicBoolean> busy = new ConcurrentHashMap<>();

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "autobid-engine");
        t.setDaemon(true);
        return t;
    });

    /**
     * Khởi tạo engine Auto-bid với các DAO cần thiết.
     * <p>
     * Engine tự quản lý executor 1 thread riêng để chạy {@link #tryAutoBid}
     * ngoài frame của Observer callback (xem giải thích về reentrancy trong
     * JavaDoc class). Caller chỉ cần inject 3 DAO và đăng ký engine làm
     * Observer qua {@code AuctionRegistry}.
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
     * Đăng ký mới hoặc cập nhật cấu hình Auto-bid. Gọi từ REST endpoint.
     * Tự xóa cache để vòng quan sát kế tiếp đọc lại từ DB.
     */
    public boolean saveConfig(String auctionId, AutoBidConfig config) {
        boolean ok = autoBidDAO.upsert(auctionId, config);
        if (ok) cache.remove(auctionId);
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
     * gọi sau mỗi thay đổi trạng thái của phiên (đặt giá mới, gia hạn, đóng,...).
     * <p>
     * Logic ở đây <b>không tự đặt giá ngay trong frame của Observer</b> — thay
     * vào đó nó:
     * </p>
     * <ol>
     *   <li>Bỏ qua nếu phiên không còn ở trạng thái {@link AuctionStatus#RUNNING}.</li>
     *   <li>Lấy "lock" CAS trên phiên (cờ {@link #busy}) để chống đệ quy: nếu
     *       một auto-bid trước đó đang xử lý, lần callback này bỏ qua hoàn toàn
     *       — sẽ có cascade vòng sau khi task trước hoàn tất.</li>
     *   <li>Submit task chạy {@link #tryAutoBid} lên executor riêng.</li>
     * </ol>
     * <p>
     * Tách thread riêng tránh tình huống synchronized block trong
     * {@code placeBid} bị giữ quá lâu khi nhiều auto-bidder cạnh tranh.
     * </p>
     *
     * @param a Auction vừa phát sinh thay đổi (do {@link Auction} truyền vào)
     */
    @Override
    public void update(Auction a) {
        if (a == null) return;
        AuctionStatus s = a.getStatus();
        if (s != AuctionStatus.RUNNING) return;

        String aid = a.getAuctionId();
        AtomicBoolean lock = busy.computeIfAbsent(aid, k -> new AtomicBoolean(false));
        if (!lock.compareAndSet(false, true)) {
            // Đang xử lý vòng auto-bid trước — bỏ qua để không lặp vô hạn
            //Nếu đang có auto bid xử lý (đang bận-true) --> bỏ qua (return)
            //Nếu không có auto bid đang xử lý (không bận-false) --> tryAutoBid
            return;
        }
        try {
            executor.submit(() -> {
                try {
                    tryAutoBid(a);
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "AutoBid error on " + aid, e);
                } finally {
                    lock.set(false);
                }
            });
        } catch (Exception e) {
            lock.set(false);
            LOG.log(Level.WARNING, "Submit auto-bid task failed", e);
        }
    }

    /**
     * Chạy một vòng auto-bid cho phiên đã cho. Có thể trigger cascade nếu có ≥2
     * auto-bidder cạnh tranh (vì sau khi engine bid, Observer này sẽ được gọi lại).
     */
    private void tryAutoBid(Auction a) {
        if (a.getStatus() != AuctionStatus.RUNNING) return;

        List<AutoBidConfig> configs = loadConfigs(a.getAuctionId());
        if (configs.isEmpty()) return;

        Bidder leader = a.getCurrentLeader();
        String leaderId = leader != null ? leader.getId() : null;
        double currentPrice = a.getCurrentPrice();

        // Tìm config có maxBid cao nhất, không phải của người đang dẫn đầu,
        // và còn khả năng đặt tiếp (maxBid > currentPrice).
        AutoBidConfig pick = null;
        for (AutoBidConfig cfg : configs) {
            if (cfg.getBidder() == null) continue;
            if (cfg.getBidder().getId().equals(leaderId)) continue;
            if (cfg.getMaxBid() <= currentPrice) continue;
            if (pick == null) {
                pick = cfg;
                continue;
            }
            // Ưu tiên maxBid cao hơn; nếu bằng nhau, người đăng ký trước thắng.
            int cmp = Double.compare(cfg.getMaxBid(), pick.getMaxBid());
            if (cmp > 0 || (cmp == 0 && cfg.compareTo(pick) < 0)) {
                pick = cfg;
            }
        }
        if (pick == null) return;

        double next = currentPrice + pick.getIncrement();
        if (next > pick.getMaxBid()) {
            next = pick.getMaxBid();
        }
        if (next <= currentPrice) return; // increment quá nhỏ — không vượt được giá hiện tại

        boolean ok = a.placeBid(pick.getBidder(), next, true);
        if (!ok) return;

        // Persist xuống DB sau khi placeBid thành công (giống flow ở BidApi).
        List<BidTransaction> bids = a.getBids();
        BidTransaction newest = bids.get(bids.size() - 1);
        bidDAO.insert(a.getAuctionId(), newest);
        bidDAO.markOutbid(a.getAuctionId(), a.getCurrentPrice());
        auctionDAO.updatePriceAndLeader(a.getAuctionId(), a.getCurrentPrice(),
                pick.getBidder().getId(), a.getStatus());
        auctionDAO.updateEndTime(a.getAuctionId(), a.getEndTime());

        LOG.log(Level.INFO, "[AutoBid] {0} đã đặt {1} cho phiên {2}",
                new Object[]{pick.getBidder().getUsername(), next, a.getAuctionId()});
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
     * bắt trong {@link #update}). Không drain task đang chờ — cho phép kết
     * thúc nhanh.
     * </p>
     */
    public void shutdown() {
        executor.shutdown();
    }

    /** Sắp xếp configs cho tools/test debug. */
    static Comparator<AutoBidConfig> priorityComparator() {
        return Comparator.<AutoBidConfig>comparingDouble(AutoBidConfig::getMaxBid).reversed()
                .thenComparing(AutoBidConfig::getRegisteredAt);
    }
}
