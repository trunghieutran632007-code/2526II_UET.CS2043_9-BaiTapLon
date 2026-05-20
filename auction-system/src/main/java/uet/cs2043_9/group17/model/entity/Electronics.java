package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;

/**
 * Lớp đại diện cho thiết bị điện tử trong hệ thống đấu giá.
 * <p>
 * Mở rộng từ {@link Item} với các thuộc tính đặc thù của thiết bị điện tử:
 * thương hiệu, model và thời hạn bảo hành.
 * </p>
 *
 * @see Item
 */
public class Electronics extends Item{
    private String brand;
    private String model;
    private int warrantyMonths;

    /**
     * Khởi tạo một thiết bị điện tử với đầy đủ thông tin.
     *
     * @param id             mã định danh duy nhất
     * @param createdAt      thời điểm tạo
     * @param name           tên sản phẩm
     * @param description    mô tả chi tiết
     * @param imageURL       đường dẫn ảnh
     * @param condition      tình trạng (Mới, Cũ, …)
     * @param brand          thương hiệu (Apple, Samsung, …)
     * @param model          mã/dòng sản phẩm
     * @param warrantyMonths số tháng bảo hành còn lại
     */
    public Electronics(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition,String brand, String model, int warrantyMonths) {
        super(id, createdAt, name, description, imageURL, condition);
        this.brand = brand;
        this.model = model;
        this.warrantyMonths = warrantyMonths;
    }

    /**
     * Trả về danh mục cố định "ELECTRONICS" cho mọi thiết bị điện tử.
     * <p>
     * Ghi đè {@link Item#getCategory()} để phân biệt với các loại vật phẩm khác.
     * </p>
     *
     * @return chuỗi {@code "ELECTRONICS"}
     */
    public String getCategory(){
        return "ELECTRONICS";
    }

    /**
     * Lấy số tháng bảo hành còn lại của thiết bị.
     *
     * @return số tháng bảo hành
     */
    public int getWarrantyMonths() {
        return warrantyMonths;
    }

    /**
     * Lấy tên thương hiệu của thiết bị.
     *
     * @return tên thương hiệu (ví dụ: "Apple", "Samsung")
     */
    public String getBrand() {
        return brand;
    }

    /** Lấy model/dòng máy của thiết bị (vd "iPhone 15 Pro Max"). */
    public String getModel() {
        return model;
    }

    /**
     * In thông tin chi tiết của thiết bị điện tử ra console.
     * <p>
     * Bao gồm: ID, tên, mô tả, danh mục, thương hiệu và thời hạn bảo hành.
     * </p>
     */
    public void printInfo(){
        System.out.println("Thong tin san pham bao gom: ");
        System.out.println("ID: " + getId());
        System.out.println("Name: " + getName());
        System.out.println("Description: " + getDescription());
        System.out.println("Category: " + getCategory());
        System.out.println("Brand: " + getBrand());
        System.out.println("Warranty Months: " + getWarrantyMonths());
    }
}