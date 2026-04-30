package uet.cs2043_9.group17.factory;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Lớp cha trừu tượng cung cấp nền tảng chung cho các Factory cụ thể.
 * Gói gọn các thuộc tính chung và logic sinh ID, thời gian khởi tạo
 * nhằm tuân thủ nguyên tắc DRY trong mẫu thiết kế Factory Method.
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
     * Sinh mã định danh (ID) duy nhất cho vật phẩm.
     *
     * @return Chuỗi UUID ngẫu nhiên.
     */
    protected String generateId() {
        return UUID.randomUUID().toString();
    }

    /**
     * Lấy thời điểm hiện tại của hệ thống làm thời gian khởi tạo vật phẩm.
     *
     * @return Đối tượng {@link LocalDateTime} đại diện cho thời điểm vật phẩm được tạo.
     */
    protected LocalDateTime generateCreatedAt() {
        return LocalDateTime.now();
    }
}