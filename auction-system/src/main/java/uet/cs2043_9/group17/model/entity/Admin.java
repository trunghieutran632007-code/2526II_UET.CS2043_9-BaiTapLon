package uet.cs2043_9.group17.model.entity;


import java.time.LocalDateTime;
import java.util.List;

/**
 * Lớp đại diện cho quản trị viên (Admin) trong hệ thống đấu giá.
 * <p>
 * Admin có các quyền đặc biệt mà người dùng thường không có, ví dụ:
 * </p>
 * <ul>
 *   <li>Khóa/đình chỉ tài khoản người dùng có hành vi vi phạm</li>
 *   <li>Hủy bỏ một phiên đấu giá khi cần thiết</li>
 *   <li>Xem toàn bộ danh sách phiên đấu giá trong hệ thống</li>
 * </ul>
 * <p>
 * Mỗi Admin có thêm thuộc tính {@code adminLevel} để phân quyền sâu hơn
 * (ví dụ: STANDARD, SUPER_ADMIN, …).
 * </p>
 *
 * @see User
 */
public class Admin extends User {
    private String adminLevel;

    /**
     * Khởi tạo một tài khoản Admin với cấp quyền chỉ định.
     *
     * @param id           mã định danh duy nhất của Admin
     * @param createdAt    thời điểm tạo tài khoản
     * @param username     tên đăng nhập
     * @param email        địa chỉ email
     * @param passwordHash mật khẩu đã được băm
     * @param role         vai trò (thông thường là "ADMIN")
     * @param adminLevel   cấp quyền của Admin (ví dụ: STANDARD, SUPER_ADMIN)
     */
    public Admin(String id, LocalDateTime createdAt,String username, String email,String passwordHash,String role, String adminLevel) {
        super(id, createdAt, username, email, passwordHash, role);
        this.adminLevel = adminLevel;
    }

    /**
     * Đình chỉ (khóa tạm thời) một tài khoản người dùng.
     * <p>
     * Dùng khi người dùng có hành vi vi phạm quy định
     * (ví dụ: gian lận khi đấu giá, không thanh toán sau khi thắng).
     * Hiện tại mới chỉ in đối tượng người dùng ra console;
     * sẽ được mở rộng để cập nhật trạng thái trong cơ sở dữ liệu.
     * </p>
     *
     * @param u người dùng cần đình chỉ
     */
    public void suspend(User u){
        System.out.println(u);
    }

    /**
     * Hủy một phiên đấu giá đang diễn ra.
     * <p>
     * Admin có thể can thiệp để hủy phiên đấu giá khi phát hiện gian lận
     * hoặc vật phẩm đăng vi phạm chính sách.
     * </p>
     *
     * @param a phiên đấu giá cần hủy
     */
    public void cancelAuction(Auction a){
        System.out.println(a);
    }

    /**
     * Xem toàn bộ danh sách phiên đấu giá trong hệ thống.
     * <p>
     * Phương thức này hiện chưa được triển khai (trả về {@code null});
     * khi hoàn thiện sẽ truy vấn từ cơ sở dữ liệu để trả về danh sách đầy đủ.
     * </p>
     *
     * @return danh sách các phiên đấu giá (tạm thời {@code null})
     */
    public List<Auction> viewAuctions(){
        return null;
    }

    /**
     * Lấy cấp quyền của Admin.
     *
     * @return chuỗi cấp quyền (STANDARD, SUPER_ADMIN, …)
     */
    public String getAdminLevel() {
        return adminLevel;
    }

    /**
     * In thông tin chi tiết của Admin ra console.
     * <p>
     * Hiện tại chỉ hiển thị cấp quyền; có thể mở rộng thêm
     * tên đăng nhập, email và các thông tin khác.
     * </p>
     */
    public void printInfo(){
        System.out.println("Admin Level: "+adminLevel);
    }

    /**
     * Trả về vai trò của tài khoản này.
     * <p>
     * Ghi đè phương thức {@link User#getRole()} để luôn trả về chuỗi cố định "Admin",
     * bất kể giá trị {@code role} được truyền vào constructor là gì.
     * </p>
     *
     * @return chuỗi {@code "Admin"}
     */
    public String getRole(){
        return "Admin";
    }
}