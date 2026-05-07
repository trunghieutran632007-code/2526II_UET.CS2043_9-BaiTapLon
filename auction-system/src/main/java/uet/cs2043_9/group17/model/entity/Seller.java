package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Lớp đại diện cho người bán (Seller) trong hệ thống đấu giá.
 * <p>
 * Seller có khả năng:
 * </p>
 * <ul>
 *   <li>Đăng vật phẩm ({@link Item}) lên hệ thống để bán đấu giá</li>
 *   <li>Tạo các phiên đấu giá ({@link Auction}) với giá khởi điểm và giá sàn</li>
 *   <li>Quản lý danh sách vật phẩm của mình</li>
 * </ul>
 * <p>
 * Mỗi Seller có thuộc tính {@code rating} - điểm đánh giá uy tín
 * dựa trên các phiên đấu giá đã thực hiện.
 * </p>
 *
 * @see User
 */
public class Seller extends User {
    private List<Item> listedItems;
    private double rating;

    /**
     * Khởi tạo một tài khoản Seller với danh sách vật phẩm và điểm uy tín.
     *
     * @param id           mã định danh duy nhất của Seller
     * @param createdAt    thời điểm tạo tài khoản
     * @param username     tên đăng nhập
     * @param email        địa chỉ email
     * @param passwordHash mật khẩu đã được băm
     * @param role         vai trò (thông thường là "SELLER")
     * @param listedItems  danh sách vật phẩm Seller đang đăng bán
     * @param rating       điểm uy tín của Seller (thường từ 0.0 đến 5.0)
     */
    public Seller(String id, LocalDateTime createdAt, String username, String email,
                  String passwordHash, String role, List<Item> listedItems, double rating) {
        super(id, createdAt, username, email, passwordHash, role);
        this.listedItems = (listedItems != null) ?  listedItems : new ArrayList<>();
        this.rating = rating;
    }

    /**
     * Thêm một vật phẩm vào danh sách đăng bán của Seller.
     *
     * @param item vật phẩm cần đăng bán
     */
    public void listItems(Item item) {
        listedItems.add(item);
    }

    /**
     * Gỡ một vật phẩm khỏi danh sách đăng bán của Seller.
     *
     * @param item vật phẩm cần gỡ
     */
    public void removeItem(Item item) {
        listedItems.remove(item);
    }

    /**
     * Lấy điểm uy tín hiện tại của Seller.
     *
     * @return giá trị {@code rating} (thường từ 0.0 đến 5.0)
     */
    public double getRating() {
        return rating;
    }

    /**
     * In thông tin Seller ra console.
     * <p>
     * Hiện chưa được triển khai chi tiết.
     * Đây là phần override bắt buộc của {@link Entity#printInfo()}.
     * </p>
     */
    public void printInfo() {
    }

    /**
     * Trả về vai trò của tài khoản này.
     * <p>
     * Ghi đè {@link User#getRole()} để luôn trả về "Seller" cố định.
     * </p>
     *
     * @return chuỗi {@code "Seller"}
     */
    public String getRole() {
        return "Seller";
    }

    /**
     * Tạo một phiên đấu giá mới cho vật phẩm của Seller.
     * <p>
     * Phương thức kiểm tra rất nhiều ràng buộc đầu vào để đảm bảo
     * phiên đấu giá được tạo ra là hợp lệ:
     * </p>
     * <ul>
     *   <li>Vật phẩm không được {@code null}</li>
     *   <li>Giá khởi điểm và giá sàn phải lớn hơn hoặc bằng 0</li>
     *   <li>Giá sàn phải lớn hơn hoặc bằng giá khởi điểm</li>
     *   <li>Thời gian bắt đầu/kết thúc không được {@code null}</li>
     *   <li>Thời gian kết thúc phải sau thời gian bắt đầu</li>
     * </ul>
     * <p>
     * Nếu vật phẩm chưa có trong danh sách của Seller, nó sẽ được tự động thêm vào.
     * Phiên đấu giá sẽ được sinh một {@code auctionId} ngẫu nhiên (UUID).
     * </p>
     *
     * @param item         vật phẩm cần đem ra đấu giá
     * @param startPrice   giá khởi điểm
     * @param reservePrice giá sàn ẩn (mức tối thiểu để Seller chấp nhận bán)
     * @param startTime    thời điểm bắt đầu phiên
     * @param endTime      thời điểm kết thúc phiên
     * @return đối tượng {@link Auction} mới nếu tham số hợp lệ; {@code null} nếu vi phạm ràng buộc
     */
    public Auction createAuction(Item item, double startPrice, double reservePrice,
                                 LocalDateTime startTime, LocalDateTime endTime) {
        // 1. Validate cac tham so dau vao
        if (item == null) {
            System.out.println("Khong the tao phien dau gia: Item khong hop le");
            return null;
        }
        if (startPrice < 0 || reservePrice < 0) {
            System.out.println("Khong the tao phien dau gia: Gia phai >= 0");
            return null;
        }
        if (reservePrice < startPrice) {
            System.out.println("Khong the tao phien dau gia: Gia san (reserve) phai >= gia khoi diem");
            return null;
        }
        if (startTime == null || endTime == null) {
            System.out.println("Khong the tao phien dau gia: Thoi gian khong hop le");
            return null;
        }
        if (!endTime.isAfter(startTime)) {
            System.out.println("Khong the tao phien dau gia: Thoi gian ket thuc phai sau thoi gian bat dau");
            return null;
        }

        // 2. Seller phai giu item nay trong danh sach cua minh
        if (listedItems != null && !listedItems.contains(item)) {
            listedItems.add(item);
        }

        // 3. Sinh id duy nhat cho phien dau gia
        String auctionId = UUID.randomUUID().toString();

        // 4. Tao va tra ve phien dau gia moi
        return new Auction(auctionId, startPrice, reservePrice, startTime, endTime);
    }
}