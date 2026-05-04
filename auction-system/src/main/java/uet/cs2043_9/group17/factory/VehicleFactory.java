package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.Vehicle;

/**
 * Factory cụ thể tạo ra các đối tượng Phương tiện giao thông ({@link Vehicle}).
 * Kế thừa các thuộc tính và logic sinh ID, thời gian từ {@link BaseItemFactory}.
 */
public class VehicleFactory extends BaseItemFactory {
    private final String make;
    private final String model;
    private final int year;
    private final int mileage;

    /**
     * Khởi tạo factory tạo phương tiện giao thông với các thông số cấu hình sẵn.
     *
     * @param name        Tên phương tiện.
     * @param description Mô tả chi tiết.
     * @param imageUrl    Đường dẫn hình ảnh.
     * @param condition   Tình trạng (VD: Mới 100%, Đã qua sử dụng).
     * @param make        Hãng sản xuất (VD: Toyota, Ford).
     * @param model       Dòng xe (VD: Camry, Ranger).
     * @param year        Năm sản xuất.
     * @param mileage     Số quãng đường đã đi (km).
     */
    public VehicleFactory(String name, String description, String imageUrl, String condition,
                          String make, String model, int year, int mileage) {
        super(name, description, imageUrl, condition);
        this.make = make;
        this.model = model;
        this.year = year;
        this.mileage = mileage;
    }

    /**
     * Tạo và trả về một đối tượng {@link Vehicle} mới.
     * ID duy nhất và thời gian khởi tạo được sinh tự động từ lớp cha.
     *
     * @return Đối tượng {@link Item} (cụ thể là {@link Vehicle}).
     */
    @Override
    public Item createItem() {
        return new Vehicle(generateId(), generateCreatedAt(), name, description, imageUrl, condition,
                make, model, year, mileage);
    }
}