package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Item;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Lớp cha trừu tượng (Abstract Class) cung cấp nền tảng cho các Factory cụ thể.
 * Gói gọn các thuộc tính chung và logic khởi tạo cơ bản (sinh ID, sinh thời gian)
 * nhằm tuân thủ nguyên tắc DRY (Don't Repeat Yourself) trong mẫu thiết kế Factory Method.
 */
public abstract class BaseItemFactory implements ItemFactory {
    protected final String name;
    protected final String description;
    protected final String imageUrl;
    protected final String condition;

    /**
     * Khởi tạo các thuộc tính cơ bản mà bất kỳ vật phẩm (Item) nào cũng cần có.
     *
     * @param name        Tên của vật phẩm.
     * @param description Mô tả chi tiết về vật phẩm.
     * @param imageUrl    Đường dẫn URL chứa hình ảnh của vật phẩm.
     * @param condition   Tình trạng hiện tại của vật phẩm (VD: Mới 100%, Đã qua sử dụng).
     */
    public BaseItemFactory(String name, String description, String imageUrl, String condition) {
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
        this.condition = condition;
    }

    /**
     * Phương thức hỗ trợ sinh mã định danh (ID) duy nhất cho vật phẩm.
     *
     * @return Chuỗi UUID ngẫu nhiên.
     */
    protected String Id() {
        return UUID.randomUUID().toString();
    }

    /**
     * Phương thức hỗ trợ lấy thời gian hiện tại của hệ thống.
     *
     * @return Đối tượng {@link LocalDateTime} đại diện cho thời điểm vật phẩm được tạo.
     */
    protected LocalDateTime CreatedAt() {
        return LocalDateTime.now();
    }
}
