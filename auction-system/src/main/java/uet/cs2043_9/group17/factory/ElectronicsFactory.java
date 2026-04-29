package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Electronics;
import uet.cs2043_9.group17.model.entity.Item;

/**
 * Factory cụ thể tạo ra các đối tượng Thiết bị điện tử ({@link Electronics}).
 * Kế thừa các thuộc tính và logic sinh ID, thời gian từ {@link BaseItemFactory}.
 */
public class ElectronicsFactory extends BaseItemFactory {
    private final String brand;
    private final String model;
    private final int warrantyMonths;

    /**
     * Khởi tạo factory tạo vật phẩm điện tử với các thông số cấu hình sẵn.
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
     * Tạo và trả về một đối tượng {@link Electronics} mới.
     * ID duy nhất và thời gian khởi tạo được sinh tự động từ lớp cha.
     *
     * @return Đối tượng {@link Item} (cụ thể là {@link Electronics}).
     */
    @Override
    public Item createItem() {
        return new Electronics(generateId(), generateCreatedAt(), name, description, imageUrl, condition,
                brand, model, warrantyMonths);
    }
}