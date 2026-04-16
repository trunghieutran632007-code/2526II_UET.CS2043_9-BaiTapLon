package uet.cs2043_9.group17;

import java.time.LocalDateTime;
/*
Lớp đại diện cho mặt hàng Điện tử (Electronics), kế thừa từ lớp trừu tượng/lớp cơ sở Item.
Cung cấp thêm các thuộc tính đặc trưng cho đồ điện tử như thương hiệu, dòng máy và thời gian bảo hành
 */
class Electronics extends Item{
    private String brand;
    private String model;
    private int warrantyMonths;
    /*
     Hàm khởi tạo đối tượng đồ điện tử.
     @param id             Mã định danh duy nhất của sản phẩm.
     @param createdAt      Thời gian tạo/đăng sản phẩm.
     @param name           Tên sản phẩm.
     @param description    Mô tả chi tiết sản phẩm.
     @param imageURL       Đường dẫn đến hình ảnh của sản phẩm.
     @param condition      Tình trạng của sản phẩm
     @param brand          Thương hiệu
     @param model          Mẫu mã/Dòng máy
     @param warrantyMonths Số tháng bảo hành
     */
    public Electronics(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition,String brand, String model, int warrantyMonths) {
        super(id, createdAt, name, description, imageURL, condition);
        this.brand = brand;
        this.model = model;
        this.warrantyMonths = warrantyMonths;
    }
    //Các hàm getter
    public String getCategory(){
        return "ELECTRONICS";
    }
    public int getWarrantyMonths() {
        return warrantyMonths;
    }
    public String getBrand() {
        return brand;
    }
    //In ra màn hình các thông tin chi tiết của sản phẩm điện tử, bao gồm cả các thuộc tính kế thừa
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