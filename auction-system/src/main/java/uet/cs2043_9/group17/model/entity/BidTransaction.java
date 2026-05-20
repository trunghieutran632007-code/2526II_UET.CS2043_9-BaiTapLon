package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Lớp đại diện cho một giao dịch trả giá (lịch sử một lần đặt giá) trong phiên đấu giá.
 * Lưu trữ thông tin về ai đặt, đặt bao nhiêu tiền, và trạng thái của lần đặt giá đó.
 */
public class BidTransaction {
    private String transactionId;
    private double amount;
    private LocalDateTime timestamp;
    private boolean isAutoBid;
    /**
     * Trạng thái của giao dịch.
     * Các giá trị thường dùng: "PENDING" (đang chờ), "VALID" (hợp lệ), "OUTBID" (đã bị người khác vượt giá).
     */
    private String status;
    // Thuộc tính tham chiếu: Lượt bid này do ai đặt
    private Bidder bidder;
    /**
     * Khởi tạo một giao dịch đặt giá mới.
     * ID giao dịch và thời gian thực hiện sẽ được tự động tạo.
     *
     * @param bidder    Người thực hiện đặt giá.
     * @param amount    Số tiền đặt giá.
     * @param isAutoBid {@code true} nếu đây là lượt đặt do hệ thống Auto-bid thực hiện, {@code false} nếu đặt thủ công.
     * @param status    Trạng thái ban đầu của giao dịch (VD: "VALID").
     */
    public BidTransaction(Bidder bidder, double amount, boolean isAutoBid, String status){
        this.transactionId = UUID.randomUUID().toString(); // tu dong sinh ID duy nhat
        this.bidder = bidder;
        this.amount = amount;
        this.isAutoBid = isAutoBid;
        this.status = status;
        this.timestamp = LocalDateTime.now();  // Ghi nhận thời gian lúc hệ thống nhận được lệnh đặt
    }

    /**
     * Constructor dùng cho DAO khi load từ DB — giữ nguyên transactionId và timestamp gốc.
     * KHÔNG dùng cho code business thông thường.
     */
    public BidTransaction(String transactionId, Bidder bidder, double amount,
                          boolean isAutoBid, String status, LocalDateTime timestamp) {
        this.transactionId = transactionId;
        this.bidder = bidder;
        this.amount = amount;
        this.isAutoBid = isAutoBid;
        this.status = status;
        this.timestamp = timestamp;
    }

    /**
     * Lấy số tiền đã đặt trong giao dịch này.
     * @return Số tiền đặt giá.
     */
    public double getAmount(){
        return amount;
    }
    /**
     * Lấy mã định danh duy nhất của giao dịch.
     * @return Mã giao dịch.
     */
    public String getTransactionId(){
        return transactionId;
    }
    /**
     * Lấy thời điểm thực hiện giao dịch đặt giá.
     * @return Thời điểm giao dịch.
     */
    public LocalDateTime getTimestamp(){
        return timestamp;
    }
    /**
     * Lấy trạng thái hiện hành của giao dịch.
     * @return Chuỗi trạng thái.
     */
    public String getStatus(){
        return status;
    }
    /**
     * Kiểm tra xem lượt đặt giá này có phải do hệ thống tự động sinh ra hay không.
     * @return {@code true} nếu là auto-bid, ngược lại là {@code false}.
     */
    public boolean isAutoBid(){
        return isAutoBid;
    }

    /**
     * Lấy thông tin người đã thực hiện giao dịch này.
     * @return Đối tượng Bidder.
     */
    public Bidder getBidder(){
        return bidder;
    }
    /**
     * Cập nhật trạng thái cho giao dịch đặt giá.
     * @param status Trạng thái mới (VD: chuyển từ "VALID" sang "OUTBID").
     */
    public void setStatus(String status){
        this.status = status;
    }
}


