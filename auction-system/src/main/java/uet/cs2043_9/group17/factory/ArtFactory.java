package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Art;
import uet.cs2043_9.group17.model.entity.Item;

/**
 * Factory cụ thể tạo ra các đối tượng Tác phẩm nghệ thuật ({@link Art}).
 * Kế thừa các thuộc tính và logic sinh ID, thời gian từ {@link BaseItemFactory}.
 */
public class ArtFactory extends BaseItemFactory {
    private final String artist;
    private final int year;
    private final String medium;

    /**
     * Khởi tạo factory tạo tác phẩm nghệ thuật với các thông số cấu hình sẵn.
     *
     * @param name        Tên tác phẩm.
     * @param description Mô tả chi tiết ý nghĩa/nội dung tác phẩm.
     * @param imageUrl    Đường dẫn hình ảnh của tác phẩm.
     * @param condition   Tình trạng bảo quản.
     * @param artist      Tên nghệ sĩ/tác giả sáng tác.
     * @param year        Năm hoàn thành tác phẩm.
     * @param medium      Chất liệu thể hiện (VD: Sơn dầu, Màu nước, Tượng đồng).
     */
    public ArtFactory(String name, String description, String imageUrl, String condition,
                      String artist, int year, String medium) {
        super(name, description, imageUrl, condition);
        this.artist = artist;
        this.year = year;
        this.medium = medium;
    }

    /**
     * Tạo và trả về một đối tượng {@link Art} mới.
     * ID duy nhất và thời gian khởi tạo được sinh tự động từ lớp cha.
     *
     * @return Đối tượng {@link Item} (cụ thể là {@link Art}).
     */
    @Override
    public Item createItem() {
        return new Art(generateId(), generateCreatedAt(), name, description, imageUrl, condition,
                artist, year, medium);
    }
}