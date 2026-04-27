package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;
/**
 * Lớp đại diện cho mặt hàng Phương tiện giao thông (Vehicle), kế thừa từ lớp Item.
 * Bổ sung các thuộc tính đặc thù của xe cộ như hãng sản xuất, dòng xe, năm sản xuất và số km đã đi.
 */
public class Vehicle extends Item{
    private String make;
    private String model;
    private int year;
    private int mileage;
    /**
     * Hàm khởi tạo đối tượng phương tiện giao thông.
     *
     * @param id          Mã định danh duy nhất.
     * @param createdAt   Thời gian tạo/đăng sản phẩm.
     * @param name        Tên phương tiện.
     * @param description Mô tả chi tiết tình trạng xe.
     * @param imageURL    URL hình ảnh của xe.
     * @param condition   Tình trạng chung.
     * @param make        Hãng sản xuất.
     * @param model       Dòng xe.
     * @param year        Năm sản xuất.
     * @param mileage     Số km đã đi .
     */
    public Vehicle(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition, String make, String model, int year, int mileage) {
        super(id, createdAt, name, description, imageURL, condition);
        this.make = make;
        this.model = model;
        this.year = year;
        this.mileage = mileage;
    }
    //Các hàm getter
    public String getCategory(){
        return "VEHICLE";
    }
    public String getMake() {
        return make;
    }
    public String getModel() {
        return model;
    }
    public int getYear() {
        return year;
    }
    public int getMileage() {
        return mileage;
    }
    //In ra màn hình các thông tin chi tiết của phương tiện giao thông.
    @Override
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