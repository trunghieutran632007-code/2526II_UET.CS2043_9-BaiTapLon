package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Art;
import uet.cs2043_9.group17.model.entity.Item;

import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Lớp Factory chuyên dùng để tạo ra các đối tượng vật phẩm thuộc loại Tác phẩm nghệ thuật (Art).
 * Áp dụng mẫu thiết kế Factory Method.
 */
public class ArtFactory implements ItemFactory {
    private final String name;
    private final String description;
    private final String imageUrl;
    private final String condition;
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
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
        this.condition = condition;
        this.artist = artist;
        this.year = year;
        this.medium = medium;
    }
    /**
     * Tiến hành tạo và trả về một đối tượng Tác phẩm nghệ thuật mới.
     * Quá trình này tự động sinh mã ID duy nhất và ghi nhận thời gian khởi tạo.
     *
     * @return Đối tượng {@link Item} (cụ thể là lớp Art).
     */
    @Override
    public Item createItem() {
        String id = UUID.randomUUID().toString();
        LocalDateTime createdAt = LocalDateTime.now();
        return new Art(id, createdAt, name, description, imageUrl, condition, artist, year, medium);
    }
}
