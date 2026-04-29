package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Art;
import uet.cs2043_9.group17.model.entity.Item;

import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Lớp Factory cụ thể chuyên dùng để "sản xuất" ra các đối tượng Tác phẩm nghệ thuật (Art).
 * Kế thừa các thuộc tính và logic cơ bản từ {@link BaseItemFactory}.
 */
public class ArtFactory extends BaseItemFactory {
    private final String artist;
    private final int year;
    private final String medium;
    /**
     * Khởi tạo nhà máy sản xuất tác phẩm nghệ thuật với các thông số cấu hình sẵn.
     *
     * @param name        Tên tác phẩm.
     * @param description Mô tả chi tiết ý nghĩa/nội dung tác phẩm.
     * @param imageUrl    Đường dẫn hình ảnh của tác phẩm.
     * @param condition   Tình trạng bảo quản.
     * @param artist      Tên nghệ sĩ/tác giả sáng tác.
     * @param year        Năm hoàn thành tác phẩm.
     * @param medium      Chất liệu/Phương tiện thể hiện (VD: Sơn dầu, Màu nước, Tượng đồng).
     */
    public ArtFactory(String name, String description, String imageUrl, String condition,
                      String artist, int year, String medium) {
        super(name, description, imageUrl, condition);
        this.artist = artist;
        this.year = year;
        this.medium = medium;
    }
    /**
     * Tiến hành tạo và trả về một đối tượng Tác phẩm nghệ thuật mới.
     * Tự động tái sử dụng logic sinh ID và thời gian từ lớp cha.
     *
     * @return Đối tượng {@link Item} (cụ thể là lớp Art).
     */
    @Override
    public Item createItem() {
        String id = java.util.UUID.randomUUID().toString();
        java.time.LocalDateTime createdAt = java.time.LocalDateTime.now();
        return new Art(id, createdAt, name, description, imageUrl, condition, artist, year, medium);
    }
}
