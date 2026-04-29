package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.Vehicle;

import java.time.LocalDateTime;
import java.util.UUID;
/**
 * Lớp Factory cụ thể chuyên dùng để "sản xuất" ra các đối tượng Phương tiện giao thông (Vehicle).
 * Kế thừa các thuộc tính và logic cơ bản từ {@link BaseItemFactory}.
 */
public class VehicleFactory extends BaseItemFactory {
    private final String make;
    private final String model;
    private final int year;
    private final int mileage;
    /**
     * Khởi tạo nhà máy sản xuất phương tiện giao thông với các thông số cấu hình sẵn.
     *
     * @param name        Tên phương tiện.
     * @param description Mô tả chi tiết.
     * @param imageUrl    Đường dẫn hình ảnh.
     * @param condition   Tình trạng (VD: Mới 100%, Đã qua sử dụng).
     * @param make        Hãng sản xuất (VD: Toyota, Ford).
     * @param model       Dòng xe (VD: Camry, Ranger).
     * @param year        Năm sản xuất.
     * @param mileage     Số quãng đường đã đi (số km/dặm).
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
     * Tiến hành tạo và trả về một đối tượng Phương tiện giao thông mới.
     * Quá trình này tự động sinh mã ID duy nhất và ghi nhận thời gian khởi tạo.
     *
     * @return Đối tượng {@link Item} (cụ thể là lớp Vehicle).
     */
    @Override
    public Item createItem() {
        String id = UUID.randomUUID().toString();
        LocalDateTime createdAt = LocalDateTime.now();
        return new Vehicle(id, createdAt, name, description, imageUrl, condition, make, model, year, mileage);
    }
}
