package uet.cs2043_9.group17.observer;

import uet.cs2043_9.group17.model.entity.Auction;

/**
 * Interface đại diện cho người quan sát (Observer) trong mẫu thiết kế Observer.
 * <p>
 * Một đối tượng triển khai interface này sẽ "đăng ký" để được thông báo
 * mỗi khi đối tượng {@link Subject} (ở đây là {@link Auction}) thay đổi trạng thái,
 * ví dụ: có người đặt giá mới, phiên đấu giá kết thúc, hoặc thời gian được gia hạn.
 * </p>
 * <p>
 * Trong dự án, lớp {@link uet.cs2043_9.group17.model.entity.Bidder} triển khai
 * Observer để nhận thông báo về diễn biến phiên đấu giá mà họ đang theo dõi.
 * </p>
 */
public interface Observer {

    /**
     * Phương thức được {@link Subject} gọi mỗi khi có thay đổi trạng thái cần thông báo.
     * <p>
     * Mỗi Observer cụ thể sẽ tự xử lý sự kiện theo cách riêng:
     * có thể in thông báo ra console, cập nhật giao diện người dùng,
     * hoặc gửi email/notification cho người dùng.
     * </p>
     *
     * @param a phiên đấu giá vừa có thay đổi (nguồn phát thông báo)
     */
    void update(Auction a);

}
