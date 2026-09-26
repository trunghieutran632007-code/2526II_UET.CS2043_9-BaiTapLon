package uet.cs2043_9.group17.model.entity;

import uet.cs2043_9.group17.observer.Observer;
import uet.cs2043_9.group17.observer.Subject;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Lớp đại diện cho một phiên đấu giá.
 * Lớp này quản lý thông tin giá cả, thời gian, trạng thái của phiên đấu giá,
 * cũng như xử lý logic đặt giá của người tham gia.
 * Áp dụng mẫu thiết kế Observer (thông qua interface Subject) để thông báo cho người xem khi có cập nhật.
 */
public class Auction implements Subject {
    // Các thuộc tính cơ bản của phiên đấu giá

    /** Mã định danh duy nhất của phiên (cũng dùng làm khóa trong {@link uet.cs2043_9.group17.server.service.AuctionRegistry}). */
    private String auctionId;
    /** Giá khởi điểm — không đổi sau khi tạo. */
    private double startPrice;
    /** Giá cao nhất hiện tại; được cập nhật mỗi khi có bid hợp lệ. */
    private double currentPrice;
    /** Giá sàn ẩn — phải đạt mới được FINISHED khi đóng phiên (nếu không sẽ CANCELED). */
    private double reservePrice;
    /** Trạng thái hiện tại của phiên (OPEN/RUNNING/FINISHED/CANCELED). */
    private AuctionStatus status;
    /** Thời điểm phiên chính thức bắt đầu nhận bid. */
    private LocalDateTime startTime;
    /** Thời điểm phiên đóng (có thể bị {@link #extendTime} đẩy lùi do anti-sniping). */
    private LocalDateTime endTime;

    // Các mối quan hệ với các lớp khác

    /** Bidder đang dẫn đầu hiện tại; {@code null} nếu chưa có ai bid. */
    private Bidder currentLeader;
    /** Lịch sử các lượt bid theo thứ tự thời gian, mới nhất ở cuối. */
    private List<BidTransaction> bids;
    /** Danh sách Observer subscribed — vd {@code SocketBroadcaster}, {@code AutoBidManager}. */
    private List<Observer> observers;
    /**
     * Scheduler dùng chung cho TẤT CẢ các phiên đấu giá.
     * <p>
     * Pool 2 thread, mỗi thread là daemon → không chặn JVM shutdown khi app đóng.
     * Dùng static để tránh việc mỗi Auction tự tạo 1 thread riêng (lãng phí
     * tài nguyên khi có nhiều phiên cùng tồn tại).
     * </p>
     */
    private static final ScheduledExecutorService SCHEDULER =
            Executors.newScheduledThreadPool(2, r -> {
                Thread t = new Thread(r, "auction-scheduler");
                t.setDaemon(true);
                return t;
            });

    /** Task scheduler đã đăng ký cho mốc start — nullable, có thể cancel khi phiên bị hủy sớm. */
    private ScheduledFuture<?> startTask;
    /** Task scheduler đã đăng ký cho mốc close — nullable, có thể bị reset khi anti-sniping gia hạn. */
    private ScheduledFuture<?> closeTask;
    /** Vật phẩm được đem ra đấu giá — quan hệ 1-1 với phiên. */
    private Item item;
    /** Người tạo phiên (chủ vật phẩm). */
    private Seller seller;

    /**
            * Khởi tạo một phiên đấu giá mới.
     *
            * @param auctionId    Mã định danh duy nhất của phiên đấu giá.
            * @param startPrice   Giá khởi điểm.
            * @param reservePrice Giá sàn ẩn (mức giá tối thiểu để người bán đồng ý bán).
            * @param startTime    Thời gian bắt đầu phiên đấu giá.
            * @param endTime      Thời gian dự kiến kết thúc phiên đấu giá.
            */
    public Auction(String auctionId, double startPrice, double reservePrice, LocalDateTime startTime, LocalDateTime endTime) {
        this.auctionId = auctionId;
        this.startPrice = startPrice;
        this.currentPrice = startPrice;
        this.reservePrice = reservePrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.bids = new ArrayList<>();
        this.observers = new ArrayList<>();


        // Trạng thái mặc định ban đầu khi vừa tạo
        this.status = AuctionStatus.OPEN;

        // Lên lịch tự động chuyển trạng thái phiên (OPEN → RUNNING → FINISHED/CANCELED)
        scheduleStartTask();
        scheduleCloseTask();
    }
    /**
     * Thêm một người quan sát (Observer) vào danh sách theo dõi phiên đấu giá.
     *
     * @param o Đối tượng Observer cần thêm (ví dụ: người dùng đang xem).
     */
    @Override
    public void addObserver(Observer o){
        observers.add(o);
    }
    /**
     * Xóa một người quan sát khỏi danh sách theo dõi.
     *
     * @param o Đối tượng Observer cần xóa.
     */
    @Override
    public void removeObserver(Observer o){
        observers.remove(o);
    }
    /**
     * Gửi thông báo cập nhật trạng thái phiên đấu giá cho tất cả những người đang theo dõi.
     */
    @Override
    public void notifyObservers() {
        for (Observer o : observers) {
            o.update(this);
        }
    }

    /**
     * Lên lịch tự động bắt đầu phiên đấu giá khi đến {@code startTime}.
     * <p>
     * Khi đến giờ, gọi {@link #start()} để chuyển trạng thái OPEN → RUNNING.
     * Nếu {@code startTime} đã qua, bắt đầu ngay lập tức.
     * </p>
     */
    private void scheduleStartTask() {
        long delayMillis = Duration.between(LocalDateTime.now(), startTime).toMillis();
        if (delayMillis > 0) {
            startTask = SCHEDULER.schedule(this::start, delayMillis, TimeUnit.MILLISECONDS);
        } else {
            start();    // startTime đã qua → bắt đầu ngay
        }
    }

    /**
     * Lên lịch tự động đóng phiên đấu giá khi đến {@code endTime}.
     * <p>
     * Sử dụng {@link #SCHEDULER} (daemon thread, không chặn JVM shutdown).
     * Nếu {@code endTime} đã qua, đóng phiên ngay lập tức.
     * </p>
     */
    private void scheduleCloseTask() {
        long delayMillis = Duration.between(LocalDateTime.now(), endTime).toMillis();
        if (delayMillis > 0) {
            closeTask = SCHEDULER.schedule(this::close, delayMillis, TimeUnit.MILLISECONDS);
        } else {
            close();    // endTime đã qua → đóng ngay
        }
    }

    /**
     * Chuyển trạng thái phiên đấu giá từ OPEN sang RUNNING.
     * <p>
     * Được gọi tự động bởi {@link #scheduleStartTask()} khi đến {@code startTime}.
     * Phương thức {@code synchronized} để tránh race condition với
     * {@link #placeBid(Bidder, double)} và {@link #close()}.
     * </p>
     */
    public synchronized void start() {
        if (this.status == AuctionStatus.OPEN) {
            this.status = AuctionStatus.RUNNING;
            notifyObservers();
        }
    }

    /**
     * Xử lý hành động đặt giá của người tham gia (lượt đặt thủ công).
     * Sử dụng từ khóa 'synchronized' để đảm bảo an toàn trong môi trường đa luồng (nhiều người đặt giá cùng lúc).
     *
     * @param b   Người tham gia (Bidder) thực hiện đặt giá.
     * @param amt Số tiền mà người tham gia muốn đặt.
     * @return {@code true} nếu việc đặt giá hợp lệ và thành công, {@code false} nếu thất bại.
     */
    public synchronized boolean placeBid(Bidder b, double amt) {
        return placeBid(b, amt, false);
    }

    /**
     * Overload cho phép engine Auto-bid đánh dấu lượt đặt là tự động.
     * Logic giống hệt {@link #placeBid(Bidder, double)} nhưng cờ {@code isAutoBid}
     * sẽ được lưu trong {@link BidTransaction} để DAO persist và UI hiển thị badge.
     *
     * @param b         người đặt giá
     * @param amt       số tiền
     * @param isAutoBid {@code true} nếu lượt này do {@code AutoBidManager} sinh ra
     * @return {@code true} nếu bid hợp lệ và được ghi nhận, {@code false} nếu bị từ chối
     *         (sai trạng thái, hết giờ, giá thấp hơn hoặc bằng giá hiện tại)
     */
    public synchronized boolean placeBid(Bidder b, double amt, boolean isAutoBid) {
        return tryPlaceBid(b, amt, isAutoBid).isPresent();
    }

    /**
     * Giống {@link #placeBid(Bidder, double, boolean)} nhưng trả về chính
     * {@link BidTransaction} vừa được tạo.
     * <p>
     * Code cần lưu bid xuống DB (BidApi, AutoBidManager) phải dùng method này thay vì
     * đọc phần tử cuối của {@link #getBids()} sau khi {@code placeBid} trả về: lúc đó
     * lock đã được nhả, một bid khác (thủ công hoặc auto-bid) có thể đã chen vào cuối
     * danh sách → lưu nhầm bid của người khác.
     * </p>
     *
     * @param b         người đặt giá
     * @param amt       số tiền; phải là số hữu hạn ({@code NaN}/{@code Infinity} bị từ chối)
     * @param isAutoBid {@code true} nếu lượt này do {@code AutoBidManager} sinh ra
     * @return bid vừa được ghi nhận, hoặc {@link Optional#empty()} nếu bị từ chối
     */
    public synchronized Optional<BidTransaction> tryPlaceBid(Bidder b, double amt, boolean isAutoBid) {
        if (this.status != AuctionStatus.RUNNING) {
            System.out.println("Buoi dau gia chua bat dau hoac da dong !");
            return Optional.empty();
        }
        if (LocalDateTime.now().isAfter(this.endTime)) {
            close();
            return Optional.empty();
        }
        // NaN/Infinity lọt qua mọi phép so sánh bên dưới: Infinity "khoá" phiên (không ai
        // vượt được), NaN khiến mọi bid sau đó — kể cả thấp hơn giá khởi điểm — đều hợp lệ.
        if (!Double.isFinite(amt)) {
            System.out.println("Gia dat cuoc khong hop le: " + amt);
            return Optional.empty();
        }
        if (amt <= this.currentPrice) {
            System.out.println("Gia dat cuoc (" + amt + ") phai lon hon gia hien tai ");
            return Optional.empty();
        }
        this.currentPrice = amt;
        this.currentLeader = b;
        BidTransaction newBid = new BidTransaction(b, amt, isAutoBid, "VALID");
        this.bids.add(newBid);

        // Anti-sniping: nếu bid xảy ra trong 30s cuối thì gia hạn thêm 30s
        long secondsLeft = Duration.between(LocalDateTime.now(), this.endTime).getSeconds();
        if (secondsLeft < 30) {
            extendTime(30);
        }

        notifyObservers();
        return Optional.of(newBid);
    }
    /**
     * Đóng phiên đấu giá.
     * <p>
     * Được gọi tự động bởi {@link #scheduleCloseTask()} khi đến {@code endTime},
     * hoặc thủ công bởi Admin/Seller. Kiểm tra giá cuối có đạt giá sàn ẩn
     * ({@code reservePrice}) hay không để phân định thắng thua.
     * </p>
     * <p>
     * Phương thức {@code synchronized} để tránh race condition với
     * {@link #placeBid(Bidder, double)} (chạy ở thread khác có thể đặt giá
     * cùng lúc scheduler đang đóng phiên).
     * </p>
     */
    /**
     * Huỷ phiên cưỡng bức bởi Admin — luôn đưa status về {@link AuctionStatus#CANCELED}
     * bất kể đã có người dẫn đầu hay chưa.
     * <p>
     * Khác với {@link #close()} (chốt winner nếu đã đạt {@code reservePrice}),
     * method này dành cho trường hợp Admin can thiệp khi phát hiện gian lận
     * hoặc vi phạm chính sách: kết quả phải là CANCELED, không bao giờ FINISHED.
     * Không cho phép huỷ nếu phiên đã {@code PAID} (đã thanh toán xong) hoặc
     * đã {@code CANCELED} sẵn.
     * </p>
     *
     * @return {@code true} nếu trạng thái thực sự được đổi sang CANCELED;
     *         {@code false} nếu phiên đã PAID/CANCELED nên không thể huỷ thêm.
     */
    public synchronized boolean forceCancel() {
        if (this.status == AuctionStatus.PAID || this.status == AuctionStatus.CANCELED) {
            return false;
        }
        if (closeTask != null) {
            closeTask.cancel(false);
            closeTask = null;
        }
        this.status = AuctionStatus.CANCELED;
        notifyObservers();
        return true;
    }

    /**
     * Đóng phiên đấu giá theo logic nghiệp vụ tự nhiên (hết giờ hoặc seller chốt).
     * <p>
     * Quy tắc:
     * <ul>
     *   <li>{@code RUNNING} + có người dẫn đầu + giá ≥ {@code reservePrice}
     *       → {@code FINISHED} (có winner).</li>
     *   <li>{@code RUNNING} không thoả 2 điều kiện trên
     *       → {@code CANCELED} (không đạt giá sàn / không ai bid).</li>
     *   <li>{@code OPEN} (chưa kịp start mà đã hết giờ)
     *       → {@code CANCELED}.</li>
     *   <li>Các trạng thái khác (đã FINISHED/CANCELED/PAID): no-op.</li>
     * </ul>
     * </p>
     * <p>
     * Khác với {@link #forceCancel()} (luôn ép CANCELED bất kể giá), method này
     * tôn trọng {@code reservePrice} — đây là điểm khác biệt then chốt.
     * </p>
     */
    public synchronized void close() {
        if (this.status == AuctionStatus.RUNNING) {
            // Nếu có người dẫn đầu và mức giá hiện tại >= giá sàn ẩn
            if (this.currentPrice >= this.reservePrice && this.currentLeader != null) {
                this.status = AuctionStatus.FINISHED;
                System.out.println("dau gia thanh cong, nguoi thang la " + this.currentLeader.getUsername());
            } else {
                // Nếu không đạt giá sàn hoặc không ai đặt giá
                this.status = AuctionStatus.CANCELED;
                System.out.println("dau gia that bai do khong dat gia san an");
            }
            notifyObservers();
        } else if (this.status == AuctionStatus.OPEN) {
            // Hết giờ mà phiên còn chưa kịp bắt đầu → coi như hủy
            this.status = AuctionStatus.CANCELED;
            System.out.println("phien bi huy do het gio truoc khi bat dau");
            notifyObservers();
        }
    }
    /**
     * Gia hạn thêm thời gian cho phiên đấu giá (thường dùng khi có người đặt giá ở những giây cuối cùng).
     *
     * @param seconds Số giây muốn gia hạn thêm.
     */
    public synchronized void extendTime(int seconds) {
        this.endTime = this.endTime.plusSeconds(seconds);
        System.out.println("da gia han them " + seconds + " giay");

        // Hủy task đóng cũ và lên lịch lại với endTime mới
        if (closeTask != null) {
            closeTask.cancel(false);
        }
        scheduleCloseTask();

        notifyObservers(); // Thông báo để giao diện người dùng cập nhật lại đồng hồ đếm ngược
    }
    /**
     * Lấy thông tin người chiến thắng phiên đấu giá.
     *
     * @return Đối tượng Bidder chiến thắng nếu phiên đấu giá đã FINISHED hoặc PAID,
     * trả về {@code null} nếu phiên chưa kết thúc hoặc bị hủy.
     */
    public Bidder getWinner(){
        if(this.status == AuctionStatus.FINISHED || this.status == AuctionStatus.PAID ){
            return this.currentLeader;
        }
        return null; // neu buoi dau gia chua ket thuc hoac bi huy
    }
    /**
     * Lấy trạng thái hiện tại của phiên đấu giá.
     *
     * @return Trạng thái hiện tại (ví dụ: OPEN, RUNNING, FINISHED, CANCELED).
     */

    public AuctionStatus getStatus() {
        return this.status;
    }

    /**
     * Lấy mã định danh duy nhất của phiên đấu giá.
     *
     * @return chuỗi {@code auctionId}
     */
    public String getAuctionId()     { return auctionId; }

    /**
     * Lấy giá khởi điểm của phiên đấu giá.
     *
     * @return giá khởi điểm
     */
    public double getStartPrice()    { return startPrice; }

    /**
     * Lấy giá cao nhất hiện tại của phiên đấu giá.
     * <p>
     * Giá này được cập nhật mỗi khi có người đặt giá hợp lệ qua {@link #placeBid(Bidder, double)}.
     * </p>
     *
     * @return giá hiện tại
     */
    public double getCurrentPrice()  { return currentPrice; }

    /**
     * Lấy giá sàn ẩn (reserve price) - mức giá tối thiểu để Seller đồng ý bán.
     * <p>
     * Nếu khi phiên đấu giá kết thúc, giá hiện tại không đạt mức này,
     * phiên sẽ được chuyển sang trạng thái {@link AuctionStatus#CANCELED}.
     * </p>
     *
     * @return giá sàn ẩn
     */
    public double getReservePrice()  { return reservePrice; }

    /**
     * Lấy thời điểm bắt đầu phiên đấu giá.
     *
     * @return đối tượng {@link LocalDateTime} biểu diễn thời điểm bắt đầu
     */
    public LocalDateTime getStartTime() { return startTime; }

    /**
     * Lấy thời điểm kết thúc dự kiến của phiên đấu giá.
     * <p>
     * Có thể bị thay đổi bởi {@link #extendTime(int)} khi có người đặt giá phút cuối.
     * </p>
     *
     * @return đối tượng {@link LocalDateTime} biểu diễn thời điểm kết thúc
     */
    public LocalDateTime getEndTime()   { return endTime; }

    /**
     * Lấy người đang dẫn đầu phiên đấu giá (đặt giá cao nhất hiện tại).
     *
     * @return {@link Bidder} đang dẫn đầu, hoặc {@code null} nếu chưa có ai đặt giá
     */
    public Bidder getCurrentLeader() { return currentLeader; }

    /**
     * Lấy vật phẩm đang được đem ra đấu giá trong phiên này.
     *
     * @return đối tượng {@link Item} của phiên đấu giá
     */
    public Item getItem()            { return item; }

    /**
     * Lấy thông tin người bán (Seller) đã tạo phiên đấu giá này.
     *
     * @return đối tượng {@link Seller}
     */
    public Seller getSeller()        { return seller; }

    /**
     * Lấy lịch sử các lượt đặt giá của phiên đấu giá.
     * <p>
     * Mỗi {@link BidTransaction} ghi nhận: ai đặt, đặt bao nhiêu, lúc nào,
     * có phải auto-bid hay không.
     * </p>
     *
     * @return danh sách các lượt đặt giá
     */
    public List<BidTransaction> getBids() { return bids; }

    /**
     * Gán vật phẩm cho phiên đấu giá.
     * <p>
     * Thường được gọi sau khi tạo phiên đấu giá để liên kết với vật phẩm tương ứng.
     * </p>
     *
     * @param item vật phẩm đem ra đấu giá
     */
    public void setItem(Item item)     { this.item = item; }

    /**
     * Gán người bán (Seller) cho phiên đấu giá.
     *
     * @param seller người bán đã tạo phiên đấu giá
     */
    public void setSeller(Seller seller) { this.seller = seller; }

    /**
     * Cập nhật trạng thái của phiên đấu giá.
     * <p>
     * Thường được dùng nội bộ hoặc bởi {@link Admin} khi cần can thiệp
     * (ví dụ: hủy phiên do vi phạm).
     * </p>
     *
     * @param status trạng thái mới
     */
    public void setStatus(AuctionStatus status) { this.status = status; }

    /**
     * Gán giá hiện tại — chỉ dùng khi DAO load Auction từ DB.
     * Không dùng cho code business thông thường (đã có {@link #placeBid}).
     *
     * @param price giá đang dẫn đầu, đọc từ cột {@code current_price} ở DB
     */
    public synchronized void setCurrentPrice(double price) { this.currentPrice = price; }

    /**
     * Gán người dẫn đầu — chỉ dùng khi DAO load Auction từ DB.
     *
     * @param leader bidder được khôi phục từ cột {@code current_leader_id}; {@code null} nếu chưa có ai bid
     */
    public synchronized void setCurrentLeader(Bidder leader) { this.currentLeader = leader; }

    /**
     * Thay toàn bộ lịch sử bid — chỉ dùng khi DAO load Auction từ DB.
     *
     * @param loaded danh sách bid đọc từ bảng {@code bids}; {@code null} sẽ được coi như rỗng
     */
    public synchronized void replaceBids(List<BidTransaction> loaded) {
        this.bids = (loaded == null) ? new ArrayList<>() : new ArrayList<>(loaded);
    }

    /**
     * Cập nhật endTime — dùng cho DAO khi anti-sniping đã đẩy endTime ở phiên trước.
     *
     * @param endTime thời điểm đóng mới; method sẽ hủy {@code closeTask} cũ và lên lịch lại
     */
    public synchronized void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
        if (closeTask != null) closeTask.cancel(false);
        scheduleCloseTask();
    }
}
