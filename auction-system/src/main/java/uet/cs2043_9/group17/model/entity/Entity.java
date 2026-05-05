package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;

/**
 * Lớp trừu tượng làm cha cho mọi thực thể (entity) trong hệ thống đấu giá.
 * <p>
 * Mục đích chính của lớp này là gom hai thuộc tính chung mà mọi thực thể
 * trong hệ thống đều cần có:
 * </p>
 * <ul>
 *   <li>{@code id}: mã định danh duy nhất của đối tượng</li>
 *   <li>{@code createdAt}: thời điểm đối tượng được tạo trong hệ thống</li>
 * </ul>
 * <p>
 * Các lớp kế thừa: {@link User} (và các lớp con của User: Admin, Seller, Bidder),
 * {@link Item} (và các lớp con: Art, Electronics, Vehicle).
 * </p>
 */
public abstract class Entity {
    private String id = "0";
    private LocalDateTime createdAt;

    /**
     * Khởi tạo một thực thể với mã định danh và thời điểm tạo.
     * <p>
     * Nếu {@code createdAt} được truyền vào là {@code null},
     * thời gian hiện tại của hệ thống sẽ được sử dụng thay thế
     * để đảm bảo thực thể luôn có thông tin thời gian hợp lệ.
     * </p>
     *
     * @param id        mã định danh duy nhất của thực thể (thường là UUID)
     * @param createdAt thời điểm tạo thực thể; có thể {@code null} (sẽ tự gán bằng thời gian hiện tại)
     */
    public Entity(String id, LocalDateTime createdAt) {
        //this.id = id;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
    }

    /**
     * Lấy mã định danh duy nhất của thực thể.
     *
     * @return chuỗi {@code id} của thực thể
     */
    public String getId() {
        return id;
    }

    /**
     * Lấy thời điểm thực thể được tạo trong hệ thống.
     *
     * @return đối tượng {@link LocalDateTime} biểu diễn thời điểm tạo
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Phương thức trừu tượng yêu cầu mỗi lớp con tự định nghĩa cách
     * in/hiển thị thông tin của mình ra console hoặc nơi khác.
     * <p>
     * Mỗi loại thực thể có cấu trúc thông tin khác nhau (ví dụ Bidder
     * cần in lịch sử bid, Vehicle cần in hãng xe, năm sản xuất, …),
     * nên phương thức này được để trừu tượng và bắt buộc lớp con triển khai.
     * </p>
     */
    public abstract void printInfo();
}