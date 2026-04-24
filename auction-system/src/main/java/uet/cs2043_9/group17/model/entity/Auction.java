package uet.cs2043_9.group17.model.entity;

import uet.cs2043_9.group17.observer.Observer;
import uet.cs2043_9.group17.observer.Subject;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.time.Duration;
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
    private String auctionId;
    private double startPrice;
    private double currentPrice;
    private double reservePrice;
    private AuctionStatus status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    // Các mối quan hệ với các lớp khác
    private Bidder currentLeader;
    private List<BidTransaction> bids;
    private List<Observer> observers;
    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> closeTask;
    private Item item;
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
     * Lên lịch tự động đóng phiên đấu giá khi đến thời gian kết thúc (endTime).
     * Sử dụng ScheduledExecutorService để thực thi hàm close().
     */
    private void scheduleCloseTask(){
        long delayMillis = Duration.between(LocalDateTime.now(), endTime).toMillis();
        if (delayMillis > 0) {
            // Hẹn giờ sau khoảng delayMillis sẽ tự động chạy hàm close()
            closeTask = scheduler.schedule(this::close, delayMillis, TimeUnit.MILLISECONDS);
        } else {
            close();  // Nếu thời gian hiện tại đã vượt qua endTime thì đóng phiên luôn
        }
    }

    /**
     * Xử lý hành động đặt giá của người tham gia.
     * Sử dụng từ khóa 'synchronized' để đảm bảo an toàn trong môi trường đa luồng (nhiều người đặt giá cùng lúc).
     *
     * @param b   Người tham gia (Bidder) thực hiện đặt giá.
     * @param amt Số tiền mà người tham gia muốn đặt.
     * @return {@code true} nếu việc đặt giá hợp lệ và thành công, {@code false} nếu thất bại.
     */
    public synchronized boolean placeBid(Bidder b, double amt) {
        // ki8eemr tra hợp lệ để đấu giá
        // Chỉ cho phép đặt giá khi phiên đấu giá đang diễn ra (RUNNING)
        if (this.status != AuctionStatus.RUNNING) {
            System.out.println("Buoi dau gia chua bat dau hoac da dong !");
            return false;
        }
        // Kiểm tra xem thời gian hiện tại đã vượt qua thời gian kết thúc chưa
        if (LocalDateTime.now().isAfter(this.endTime)){
            close();
            return false;
        }
        if (amt <= this.currentPrice){
            System.out.println("Gia dat cuoc ("+ amt +") phai lon hon gia hien tai ");
            return false;
        }
        // Cập nhật giá và người dẫn đầu mới
        this.currentPrice = amt;
        this.currentLeader = b;
        // Lưu lại lịch sử giao dịch đặt giá
        BidTransaction newBid = new BidTransaction(b, amt, false, "VALID");
        this.bids.add(newBid);

        // Thông báo sự thay đổi (giá mới, người dẫn đầu mới) cho tất cả người xem
        notifyObservers();
        notifyObservers();
        return true;
    }
    /**
     * Đóng phiên đấu giá.
     * Kiểm tra xem giá cuối cùng có đạt mức giá sàn (reservePrice) hay không để phân định thắng thua.
     */
    public void close(){
        if (this.status == AuctionStatus.RUNNING){
            // Nếu có người dẫn đầu và mức giá hiện tại >= giá sàn ẩn
            if (this.currentPrice >= this.reservePrice && this.currentLeader != null){
                this.status = AuctionStatus.FINISHED;
                System.out.println("dau gia thanh cong, nguoi thang la "+ this.currentLeader.getUsername());
            }else{
                // Nếu không đạt giá sàn hoặc không ai đặt giá
                this.status = AuctionStatus.CANCELED;
                System.out.println("dau gia that bai do khong dat gia san an");
            }
            notifyObservers(); // thông báo trajng thái kê thúc cho ngời xem
        }
    }
    /**
     * Gia hạn thêm thời gian cho phiên đấu giá (thường dùng khi có người đặt giá ở những giây cuối cùng).
     *
     * @param seconds Số giây muốn gia hạn thêm.
     */
    public void extendTime(int seconds){
        this.endTime = this.endTime.plusSeconds(seconds);
        System.out.println("da gia han them" + seconds+ "giay");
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

    // Thêm vào cuối Auction.java — các getter còn thiếu
    public String getAuctionId()     { return auctionId; }
    public double getStartPrice()    { return startPrice; }
    public double getCurrentPrice()  { return currentPrice; }
    public double getReservePrice()  { return reservePrice; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime()   { return endTime; }
    public Bidder getCurrentLeader() { return currentLeader; }
    public Item getItem()            { return item; }
    public Seller getSeller()        { return seller; }
    public List<BidTransaction> getBids() { return bids; }

    public void setItem(Item item)     { this.item = item; }
    public void setSeller(Seller seller) { this.seller = seller; }
    public void setStatus(AuctionStatus status) { this.status = status; }
}
