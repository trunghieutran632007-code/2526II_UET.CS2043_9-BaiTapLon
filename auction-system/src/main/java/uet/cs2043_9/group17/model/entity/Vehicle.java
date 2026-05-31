package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;

/**
 * Lớp đại diện cho phương tiện giao thông trong hệ thống đấu giá.
 * <p>
 * Mở rộng từ {@link Item} với các thuộc tính đặc thù của phương tiện:
 * hãng sản xuất, dòng/model, năm sản xuất và số km đã đi.
 * </p>
 *
 * @see Item
 */
public class Vehicle extends Item{
    private String make;
    private String model;
    private int year;
    private int mileage;

    /**
     * Khởi tạo một phương tiện giao thông với đầy đủ thông tin.
     *
     * @param id          mã định danh duy nhất
     * @param createdAt   thời điểm tạo
     * @param name        tên phương tiện
     * @param description mô tả chi tiết
     * @param imageURL    đường dẫn ảnh
     * @param condition   tình trạng (Mới 100%, Đã qua sử dụng, …)
     * @param make        hãng sản xuất (Toyota, Ford, …)
     * @param model       dòng xe (Camry, Ranger, …)
     * @param year        năm sản xuất
     * @param mileage     số quãng đường đã đi (km)
     */
    public Vehicle(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition, String make, String model, int year, int mileage) {
        super(id, createdAt, name, description, imageURL, condition);
        this.make = make;
        this.model = model;
        this.year = year;
        this.mileage = mileage;
    }

    /**
     * Trả về danh mục cố định "VEHICLE" cho mọi phương tiện giao thông.
     * <p>
     * Ghi đè {@link Item#getCategory()} để phân biệt với các loại vật phẩm khác.
     * </p>
     *
     * @return chuỗi {@code "VEHICLE"}
     */
    public String getCategory(){
        return "VEHICLE";
    }

    /**
     * Lấy hãng sản xuất của phương tiện.
     *
     * @return tên hãng (ví dụ: "Toyota", "Honda")
     */
    public String getMake() {
        return make;
    }

    /**
     * Lấy dòng/model của phương tiện.
     *
     * @return tên dòng xe (ví dụ: "Camry", "Civic")
     */
    public String getModel() {
        return model;
    }

    /**
     * Lấy năm sản xuất của phương tiện.
     *
     * @return năm sản xuất (số nguyên 4 chữ số)
     */
    public int getYear() {
        return year;
    }

    /**
     * Lấy số km đã đi của phương tiện.
     *
     * @return số km đã đi
     */
    public int getMileage() {
        return mileage;
    }

    /**
     * In thông tin chi tiết của phương tiện ra console.
     * <p>
     * Bao gồm: ID, tên, mô tả, danh mục, hãng, dòng xe, năm sản xuất và số km đã đi.
     * </p>
     */
    public void printInfo(){
        System.out.println("Thong tin san pham bao gom: ");
        System.out.println("ID: " + getId());
        System.out.println("Name: " + getName());
        System.out.println("Description: " + getDescription());
        System.out.println("Category: " + getCategory());
        System.out.println("Make: " + getMake());
        System.out.println("Model: " + getModel());
        System.out.println("Year: " + getYear());
        System.out.println("Mileage: " + getMileage());
    }
}