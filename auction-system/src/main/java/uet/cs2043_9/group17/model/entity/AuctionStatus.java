package uet.cs2043_9.group17.model.entity;

/**
 * Enum biểu diễn các trạng thái khả dĩ trong vòng đời của một phiên đấu giá.
 * <p>
 * Vòng đời điển hình của một phiên đấu giá:
 * </p>
 * <pre>
 *   OPEN  →  RUNNING  →  FINISHED  →  PAID
 *                  ↘  CANCELED
 * </pre>
 * <p>
 * Việc dùng enum thay cho String giúp tránh sai chính tả khi so sánh
 * và tận dụng được kiểm tra kiểu (type-safety) của trình biên dịch.
 * </p>
 */
public enum AuctionStatus {
    /** Phiên đấu giá đã được tạo nhưng chưa đến giờ bắt đầu (chưa nhận bid). */
    OPEN,
    /** Phiên đang nhận lượt đặt giá (startTime ≤ thời gian hiện tại ≤ endTime). */
    RUNNING,
    /** Phiên đã hết giờ và xác định được người chiến thắng (winner). */
    FINISHED,
    /** Người chiến thắng đã hoàn tất thanh toán cho vật phẩm trúng đấu giá. */
    PAID,
    /** Phiên bị hủy (do Admin can thiệp hoặc giá không đạt mức sàn ẩn — reservePrice). */
    CANCELED
}
