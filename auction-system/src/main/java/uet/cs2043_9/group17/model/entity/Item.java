package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;

/**
 * Lớp trừu tượng đại diện cho một vật phẩm bất kỳ trong hệ thống đấu giá.
 * <p>
 * Đây là lớp cha chung cho ba loại vật phẩm cụ thể:
 * </p>
 * <ul>
 *   <li>{@link Art} - tác phẩm nghệ thuật (tranh, tượng, …)</li>
 *   <li>{@link Electronics} - thiết bị điện tử (điện thoại, laptop, …)</li>
 *   <li>{@link Vehicle} - phương tiện giao thông (xe máy, ô tô, …)</li>
 * </ul>
 * <p>
 * Lớp lưu các thuộc tính chung mà mọi vật phẩm đều có:
 * tên, mô tả, hình ảnh và tình trạng.
 * </p>
 *
 * @see Entity
 */
public abstract class Item extends Entity {
    private String name;
    private String description;
    private String imageUrl;
    private String condition;

    /**
     * Khởi tạo một vật phẩm với đầy đủ thông tin cơ bản.
     *
     * @param id          mã định danh duy nhất của vật phẩm
     * @param createdAt   thời điểm vật phẩm được tạo
     * @param name        tên vật phẩm
     * @param description mô tả chi tiết về vật phẩm
     * @param imageUrl    đường dẫn URL chứa hình ảnh
     * @param condition   tình trạng vật phẩm (Mới 100%, Đã qua sử dụng, …)
     */
    public Item(String id, LocalDateTime createdAt, String name, String description, String imageUrl, String condition) {
        super(id,createdAt);
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
        this.condition = condition;
    }

    /**
     * Lấy danh mục (category) của vật phẩm.
     * <p>
     * Mặc định trả về chuỗi rỗng. Mỗi lớp con sẽ ghi đè để trả về
     * danh mục cụ thể (ví dụ: "ART", "ELECTRONICS", "VEHICLE").
     * </p>
     *
     * @return chuỗi danh mục của vật phẩm
     */
    public String getCategory(){return "";}

    /**
     * Lấy mô tả chi tiết của vật phẩm.
     *
     * @return chuỗi mô tả
     */
    public String getDescription() {
        return this.description;
    }

    /**
     * Lấy tên của vật phẩm.
     *
     * @return tên vật phẩm
     */
    public String getName() {
        return name;
    }

    /**
     * Lấy tình trạng hiện tại của vật phẩm.
     *
     * @return chuỗi mô tả tình trạng (ví dụ: "Mới 100%", "Đã qua sử dụng")
     */
    public String getCondition() {
        return condition;
    }

    /**
     * Lấy đường dẫn hình ảnh của vật phẩm.
     *
     * @return URL hình ảnh
     */
    public String getImageUrl() {
        return imageUrl;
    }

    /**
     * Phương thức trừu tượng yêu cầu mỗi loại vật phẩm tự định nghĩa
     * cách in thông tin chi tiết của riêng mình.
     * <p>
     * Mỗi loại vật phẩm có những thuộc tính riêng cần hiển thị
     * (ví dụ: Vehicle in hãng/dòng xe, Art in nghệ sĩ/chất liệu),
     * nên phương thức được để abstract.
     * </p>
     */
    public abstract void printInfo();
}