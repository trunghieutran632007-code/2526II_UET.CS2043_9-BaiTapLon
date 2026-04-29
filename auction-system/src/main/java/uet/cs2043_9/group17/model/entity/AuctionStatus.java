package uet.cs2043_9.group17.model.entity;

public enum AuctionStatus {
    OPEN,       // Đã tạo, chưa đến giờ bắt đầu
    RUNNING,    // Đang nhận bid (startTime ≤ now ≤ endTime)
    FINISHED,   // Hết giờ, xác định winner
    PAID,       // Winner đã thanh toán
    CANCELED    // Admin hủy hoặc không đủ giá reserve
}
