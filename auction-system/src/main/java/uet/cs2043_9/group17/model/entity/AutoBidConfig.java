package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;
/**
 * Lớp cấu hình tính năng Đặt giá tự động (Auto-Bid) cho một người chơi.
 * Lớp này thực thi interface Comparable để có thể sắp xếp thứ tự ưu tiên
 * dựa trên thời gian đăng ký (ai đăng ký trước được ưu tiên trước).
 */
public class AutoBidConfig implements Comparable<AutoBidConfig> {
    private double maxBid;
    private double increment;
    private LocalDateTime registeredAt;

    // Thuộc tính tham chiếu: 1 Bidder sẽ có 1 cấu hình AutoBid tương ứng
    private Bidder bidder;

    /**
     * Khởi tạo cấu hình đặt giá tự động.
     *
     * @param bidder    Người tham gia kích hoạt tính năng này.
     * @param maxBid    Mức giá tối đa mà người dùng sẵn sàng trả.
     * @param increment Bước giá cộng thêm mỗi lần hệ thống tự động trả giá.
     */
    public AutoBidConfig(Bidder bidder, double maxBid, double increment){
        this(bidder, maxBid, increment, LocalDateTime.now());
    }

    /**
     * Constructor mở rộng giữ nguyên {@code registeredAt} — dùng khi DAO load từ DB
     * để đảm bảo thứ tự ưu tiên trong {@link java.util.PriorityQueue} khớp với
     * thứ tự đăng ký gốc.
     */
    public AutoBidConfig(Bidder bidder, double maxBid, double increment, LocalDateTime registeredAt){
        this.bidder = bidder;
        this.maxBid = maxBid;
        this.increment = increment;
        this.registeredAt = registeredAt != null ? registeredAt : LocalDateTime.now();
    }

    /**
     * Lấy mức giá tối đa được phép đặt tự động.
     * @return Mức giá tối đa.
     */
    public double getMaxBid(){
        return maxBid;
    }
    /**
     * Lấy bước giá tự động tăng lên mỗi lần tranh giá.
     * @return Bước giá.
     */
    public double getIncrement(){
        return increment;
    }
    /**
     * Lấy thời điểm người dùng đăng ký cấu hình này.
     * @return Thời điểm đăng ký.
     */
    public LocalDateTime getRegisteredAt(){
        return registeredAt;
    }
    /**
     * Lấy thông tin người dùng sở hữu cấu hình này.
     * @return Đối tượng Bidder.
     */
    public Bidder getBidder(){
        return bidder;
    }

    /**
     * So sánh hai cấu hình AutoBid để xác định độ ưu tiên.
     * Dùng cho việc xếp hạng trong cấu trúc dữ liệu như PriorityQueue.
     *
     * @param other Cấu hình AutoBid khác để so sánh.
     * @return Số âm nếu cấu hình này đăng ký TRƯỚC (được ưu tiên lên đầu hàng đợi),
     * số dương nếu đăng ký SAU, và 0 nếu cùng thời điểm.
     */
    @Override
    public int compareTo(AutoBidConfig other){
        // So sánh thời gian đăng ký:
        // Nếu this.registeredAt TRƯỚC other.registeredAt -> trả về số âm (ưu tiên lên đầu hàng đợi)
        return this.registeredAt.compareTo(other.registeredAt);
    }
}
