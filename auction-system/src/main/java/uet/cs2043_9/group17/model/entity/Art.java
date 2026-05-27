package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;

/**
 * Lớp đại diện cho vật phẩm nghệ thuật trong hệ thống đấu giá.
 * <p>
 * Mở rộng từ {@link Item} với các thuộc tính đặc thù của tác phẩm nghệ thuật:
 * tên nghệ sĩ, năm sáng tác và chất liệu thể hiện (sơn dầu, màu nước, tượng đồng…).
 * </p>
 *
 * @see Item
 */
public class Art extends Item{
    /** Tên nghệ sĩ/tác giả sáng tác. */
    private String artist;
    /** Năm hoàn thành tác phẩm. */
    private int year;
    /** Chất liệu thể hiện (vd "Sơn dầu", "Màu nước", "Tượng đồng"). */
    private String medium;

    /**
     * Khởi tạo một tác phẩm nghệ thuật với đầy đủ thông tin.
     *
     * @param id          mã định danh duy nhất
     * @param createdAt   thời điểm tạo
     * @param name        tên tác phẩm
     * @param description mô tả nội dung/ý nghĩa tác phẩm
     * @param imageURL    đường dẫn ảnh
     * @param condition   tình trạng bảo quản
     * @param artist      tên nghệ sĩ/tác giả
     * @param year        năm hoàn thành
     * @param medium      chất liệu thể hiện (Sơn dầu, Màu nước, …)
     */
    public Art(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition, String artist, int year, String medium) {
        super(id, createdAt, name, description, imageURL, condition);
        this.artist = artist;
        this.year = year;
        this.medium = medium;
    }

    /**
     * Trả về danh mục cố định "ART" cho mọi tác phẩm nghệ thuật.
     * <p>
     * Ghi đè {@link Item#getCategory()} để phân biệt với các loại vật phẩm khác.
     * </p>
     *
     * @return chuỗi {@code "ART"}
     */
    public String getCategory(){
        return "ART";
    }

    /**
     * Lấy tên nghệ sĩ/tác giả của tác phẩm.
     *
     * @return tên nghệ sĩ
     */
    public String getArtist() {
        return artist;
    }

    /**
     * Lấy chất liệu thể hiện của tác phẩm.
     *
     * @return chuỗi mô tả chất liệu (ví dụ: "Sơn dầu", "Tượng đồng")
     */
    public String getMedium() {
        return medium;
    }

    /**
     * Lấy năm sáng tác/hoàn thành tác phẩm.
     *
     * @return năm (vd 1889)
     */
    public int getYear() {
        return year;
    }

    /**
     * In thông tin chi tiết của tác phẩm nghệ thuật ra console.
     * <p>
     * Bao gồm: ID, tên, mô tả, danh mục, tên nghệ sĩ và chất liệu.
     * </p>
     */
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