package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Electronics;
import uet.cs2043_9.group17.model.entity.Item;

import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Lớp Factory cụ thể chuyên dùng để "sản xuất" ra các đối tượng Thiết bị điện tử (Electronics).
 * Kế thừa các thuộc tính và logic cơ bản từ {@link BaseItemFactory}.
 */
public class ElectronicsFactory extends BaseItemFactory {
    private final String brand;
    private final String model;
    private final int warrantyMonths;
    /**
     * Khởi tạo nhà máy sản xuất vật phẩm điện tử với các thông số cấu hình sẵn.
     *
     * @param name           Tên sản phẩm điện tử.
     * @param description    Mô tả chi tiết sản phẩm.
     * @param imageUrl       Đường dẫn hình ảnh của sản phẩm.
     * @param condition      Tình trạng sản phẩm (VD: Mới, Cũ).
     * @param brand          Thương hiệu (VD: Apple, Samsung).
     * @param model          Mã mẫu mã sản phẩm.
     * @param warrantyMonths Số tháng bảo hành.
     */
    public ElectronicsFactory(String name, String description, String imageUrl, String condition,
                              String brand, String model, int warrantyMonths) {
       super(name, description, imageUrl, condition);
        this.brand = brand;
        this.model = model;
        this.warrantyMonths = warrantyMonths;
    }
    /**
     * Tiến hành tạo và trả về một đối tượng Điện tử mới dựa trên các thông số đã cấu hình.
     * Quá trình này tự động sinh mã ID duy nhất và ghi nhận thời gian khởi tạo.
     * @return Đối tượng {@link Item} (cụ thể là lớp Electronics).
     */
    @Override
    public Item createItem() {
        String id = UUID.randomUUID().toString();
        LocalDateTime createdAt = LocalDateTime.now();
        return new Electronics(id, createdAt, name, description, imageUrl, condition, brand, model, warrantyMonths);
    }
}
