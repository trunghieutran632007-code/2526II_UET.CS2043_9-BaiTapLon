package uet.cs2043_9.group17.observer;

/**
 * Interface đại diện cho đối tượng "phát thông báo" (Subject) trong mẫu thiết kế Observer.
 * <p>
 * Một đối tượng triển khai Subject sẽ duy trì danh sách các {@link Observer}
 * đang theo dõi nó, và có nhiệm vụ thông báo cho tất cả các Observer này
 * mỗi khi trạng thái nội bộ thay đổi.
 * </p>
 * <p>
 * Trong dự án này, {@link uet.cs2043_9.group17.model.entity.Auction} triển khai Subject
 * để thông báo cho các {@link uet.cs2043_9.group17.model.entity.Bidder}
 * mỗi khi có sự kiện đặt giá hoặc thay đổi trạng thái phiên đấu giá.
 * </p>
 */
public interface Subject {

    /**
     * Đăng ký một Observer mới vào danh sách theo dõi.
     * <p>
     * Sau khi gọi phương thức này, đối tượng {@code o} sẽ được nhận thông báo
     * mỗi lần Subject phát {@link #notifyObservers()}.
     * </p>
     *
     * @param o đối tượng Observer cần đăng ký
     */
    void addObserver(Observer o);

    /**
     * Hủy đăng ký một Observer khỏi danh sách theo dõi.
     * <p>
     * Sau khi gọi phương thức này, đối tượng {@code o} sẽ không còn nhận
     * thông báo từ Subject nữa.
     * </p>
     *
     * @param o đối tượng Observer cần hủy đăng ký
     */
    void removeObserver(Observer o);

    /**
     * Gửi thông báo đến tất cả các Observer đang đăng ký.
     * <p>
     * Phương thức này thường được gọi nội bộ bởi Subject mỗi khi có thay đổi
     * trạng thái quan trọng, ví dụ: có người đặt giá mới, phiên đấu giá đóng,
     * hoặc giá hiện tại thay đổi.
     * </p>
     */
    void notifyObservers();
}
