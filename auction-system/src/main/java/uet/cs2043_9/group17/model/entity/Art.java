package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;
/**
 Lớp đại diện cho mặt hàng Tác phẩm nghệ thuật (Art), kế thừa từ lớp Item.
 Bổ sung các thuộc tính đặc thù của tác phẩm nghệ thuật như nghệ sĩ, năm sáng tác và chất liệu.
 */
public class Art extends Item{
    private String artist;
    private int year;
    private String medium;
    /**
     * Hàm khởi tạo đối tượng tác phẩm nghệ thuật.
     *
     * @param id          Mã định danh duy nhất.
     * @param createdAt   Thời gian tạo/đăng sản phẩm.
     * @param name        Tên tác phẩm.
     * @param description Mô tả chi tiết.
     * @param imageURL    URL hình ảnh của tác phẩm.
     * @param condition   Tình trạng bảo quản.
     * @param artist      Tên nghệ sĩ/tác giả sáng tác.
     * @param year        Năm sáng tác.
     * @param medium      Chất liệu sử dụng (ví dụ: Sơn dầu, Màu nước, Gỗ).
     */
    public Art(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition, String artist, int year, String medium) {
        super(id, createdAt, name, description, imageURL, condition);
        this.artist = artist;
        this.year = year;
        this.medium = medium;
    }
    //Các hàm getter
    public String getCategory(){
        return "ART";
    }
    public String getArtist() {
        return artist;
    }
    public String getMedium() {
        return medium;
    }
    //In ra màn hình các thông tin chi tiết của tác phẩm nghệ thuật
    @Override
    public void printInfo(){
        System.out.println("Thong tin san pham bao gom: ");
        System.out.println("ID: " + getId());
        System.out.println("Name: " + getName());
        System.out.println("Description: " + getDescription());
        System.out.println("Category: " + getCategory());
        System.out.println("Artist: " + getArtist());
        System.out.println("Medium: " + getMedium());
    }
}