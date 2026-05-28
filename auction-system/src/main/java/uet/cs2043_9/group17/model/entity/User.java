package uet.cs2043_9.group17.model.entity;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;

/**
 * Lớp trừu tượng đại diện cho người dùng trong hệ thống đấu giá.
 * <p>
 * Đây là lớp cha chung cho ba loại người dùng cụ thể:
 * </p>
 * <ul>
 *   <li>{@link Admin} - quản trị viên hệ thống</li>
 *   <li>{@link Seller} - người bán/đăng vật phẩm để đấu giá</li>
 *   <li>{@link Bidder} - người tham gia đấu giá</li>
 * </ul>
 * <p>
 * Lớp lưu trữ các thông tin chung mà mọi tài khoản đều cần có:
 * tên đăng nhập, email, mật khẩu (dạng băm) và vai trò trong hệ thống.
 * </p>
 *
 * @see Entity
 */
public abstract class User extends Entity {
    String url = "jdbc:mysql://localhost:3306/my_app";
    String dbUser = "root";

    private String username;
    private String email;
    private String passwordHash;
    private String role;
    private boolean suspended;

    /**
     * Khởi tạo một tài khoản người dùng với đầy đủ thông tin cơ bản.
     *
     * @param id           mã định danh duy nhất của người dùng (thường là UUID)
     * @param createdAt    thời điểm tạo tài khoản
     * @param username     tên đăng nhập (dùng để đăng nhập vào hệ thống)
     * @param email        địa chỉ email liên hệ
     * @param passwordHash mật khẩu đã được băm (hash) - không lưu mật khẩu thô
     * @param role         vai trò trong hệ thống: ADMIN, SELLER, hoặc BIDDER
     */
    public User(String id, LocalDateTime createdAt, String username, String email, String passwordHash, String role) {
        super(id, createdAt);
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role; // BUG FIX: trước đây bị thiếu dòng này
    }

    /**
     * Lấy chuỗi mật khẩu đã được băm của người dùng.
     * <p>
     * Lưu ý: phương thức trả về dạng băm, không phải mật khẩu gốc.
     * </p>
     *
     * @return chuỗi mật khẩu băm
     */
    public String getPassword() { return passwordHash; }

    /**
     * Lấy tên đăng nhập của người dùng.
     *
     * @return chuỗi {@code username}
     */
    public String getUsername() { return username; }

    /**
     * Lấy địa chỉ email của người dùng.
     *
     * @return chuỗi email
     */
    public String getEmail() { return email; }

    /**
     * Lấy vai trò của người dùng trong hệ thống.
     *
     * @return chuỗi vai trò (ADMIN / SELLER / BIDDER)
     */
    public String getRole() { return role; }

    /**
     * Cập nhật vai trò của người dùng.
     * <p>
     * Chủ yếu dùng từ phía Admin (qua endpoint {@code POST /admin/users/{id}/role})
     * để nâng/hạ quyền. Không validate giá trị — caller chịu trách nhiệm
     * truyền đúng {@code "ADMIN"} / {@code "SELLER"} / {@code "BIDDER"}.
     * </p>
     *
     * @param role vai trò mới
     */
    public void setRole(String role) { this.role = role; }

    /**
     * Kiểm tra tài khoản có đang bị Admin đình chỉ hay không.
     * <p>
     * Khi {@code true}: server từ chối {@code POST /auth/login} và
     * {@code POST /auctions/{id}/bids} cho user này.
     * </p>
     *
     * @return {@code true} nếu tài khoản bị đình chỉ
     */
    public boolean isSuspended() { return suspended; }

    /**
     * Cập nhật trạng thái đình chỉ của tài khoản.
     * <p>
     * Chỉ Admin được phép gọi (qua endpoint {@code POST /admin/users/{id}/suspend}).
     * Trạng thái được persist vào cột {@code users.suspended} bởi
     * {@code UserDAO.setSuspended}.
     * </p>
     *
     * @param suspended {@code true} để đình chỉ, {@code false} để gỡ
     */
    public void setSuspended(boolean suspended) { this.suspended = suspended; }

    /**
     * Thực hiện đăng nhập đơn giản: so sánh mật khẩu nhập vào với mật khẩu băm đã lưu.
     * <p>
     * Lưu ý: trong môi trường thực tế, phương thức này nên so sánh sau khi đã băm
     * mật khẩu nhập vào (ví dụ dùng BCrypt) thay vì so sánh trực tiếp.
     * </p>
     *
     * @param password mật khẩu được người dùng nhập vào để đăng nhập
     * @return {@code true} nếu mật khẩu trùng khớp, {@code false} nếu sai
     */
    public boolean login(String password) { return passwordHash.equals(password); }

    /**
     * Thực hiện đăng xuất khỏi hệ thống.
     * <p>
     * Hiện tại chỉ in thông báo ra console; sẽ được mở rộng để xử lý
     * dọn dẹp session hoặc cập nhật trạng thái đăng nhập trong DB.
     * </p>
     */
    public void logout() { System.out.println("Logged out"); }
}