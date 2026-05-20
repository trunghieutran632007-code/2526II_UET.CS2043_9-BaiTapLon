package uet.cs2043_9.group17.client.net;

import java.time.LocalDateTime;

/**
 * Interface mà các controller phía client implement để nhận sự kiện realtime
 * từ {@link SocketSubscriber}.
 * <p>
 * Mọi callback được gọi trên thread của {@link SocketSubscriber}, KHÔNG phải
 * JavaFX Application Thread. Implementer phải tự {@code Platform.runLater}
 * khi cần cập nhật UI.
 * </p>
 */
public interface SocketEventListener {

    /**
     * Khi có lượt đặt giá mới cho phiên đang theo dõi.
     *
     * @param auctionId       mã phiên
     * @param currentPrice    giá mới (VNĐ)
     * @param leaderUserId    id người dẫn đầu (có thể {@code "NONE"})
     * @param leaderUsername  username người dẫn đầu (có thể {@code "NONE"})
     * @param bidCount        tổng số bid hiện tại
     * @param bidTime         thời điểm bid mới
     * @param autoBid         {@code true} nếu lượt bid này do auto-bid engine sinh ra
     */
    default void onBidUpdate(String auctionId, double currentPrice, String leaderUserId,
                             String leaderUsername, int bidCount, LocalDateTime bidTime,
                             boolean autoBid) { }

    /** Khi anti-sniping đẩy endTime. */
    default void onTimeExtended(String auctionId, LocalDateTime newEndTime) { }

    /**
     * Khi phiên đóng (FINISHED hoặc CANCELED).
     *
     * @param winnerUserId   id người thắng; {@code "NONE"} nếu CANCELED hoặc không có ai
     * @param winnerUsername username người thắng; {@code "NONE"} tương tự
     */
    default void onAuctionClosed(String auctionId, String finalStatus,
                                 String winnerUserId, String winnerUsername,
                                 double finalPrice) { }

    /** Người dùng hiện tại vừa bị vượt giá. */
    default void onOutbid(String auctionId, double newPrice) { }

    /** Mất hoặc khôi phục kết nối với server. */
    default void onConnectionChanged(boolean connected) { }
}
