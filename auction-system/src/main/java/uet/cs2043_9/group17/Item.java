package uet.cs2043_9.group17;

import java.time.LocalDateTime;
/**
 Lớp trừu tượng đại diện cho một mặt hàng (Item) trong hệ thống, kế thừa từ Entity.
 Lưu trữ các thông tin cơ bản chung cho mọi loại sản phẩm mang ra đấu giá.
 */
public abstract class Item extends Entity{
    private String name;
    private String description;
    private String imageUrl;
    private String condition;
    /**
     Hàm khởi tạo đối tượng Item.
     @param id          Mã định danh duy nhất của mặt hàng.
     @param createdAt   Thời gian tạo/đăng mặt hàng.
     @param name        Tên mặt hàng.
     @param description Mô tả chi tiết về mặt hàng.
     @param imageURL    Đường dẫn URL chứa hình ảnh của mặt hàng.
     @param condition   Tình trạng hiện tại của mặt hàng (ví dụ: Mới, Đã qua sử dụng).
     */
    public Item(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition) {
        super(id,createdAt);
        this.name = name;
        this.description = description;
        this.imageUrl = imageURL;
        this.condition = condition;
    }
    //Các hàm getter
    public String getCategory(){return "";}
    public String getDescription() {
        return this.description;
    }
    public String getName() {
        return name;
    }
    public String getCondition() {
        return condition;
    }
    public String getImageUrl() {
        return imageUrl;
    }
    //Phương thức trừu tượng yêu cầu các lớp con mô tả chi tiết thông tin mặt hàng.
    public abstract void printInfo();
}