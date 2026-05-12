package uet.cs2043_9.group17.controller_DEMO;

import uet.cs2043_9.group17.model.entity.Admin;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Lớp điều khiển cơ sở dữ liệu - áp dụng mẫu thiết kế <b>Singleton</b>.
 * <p>
 * Đảm bảo toàn bộ ứng dụng chỉ sử dụng <b>MỘT instance duy nhất</b> để truy cập
 * cơ sở dữ liệu MySQL, tránh tạo trùng nhiều đối tượng controller và thống nhất
 * một điểm vào cho tất cả các thao tác DB (xác thực đăng nhập, thêm người dùng,
 * cập nhật vai trò, ...).
 * </p>
 * <p>
 * Sử dụng kỹ thuật <b>Initialization-on-demand holder idiom</b> (Bill Pugh
 * Singleton) để đạt được:
 * </p>
 * <ul>
 *   <li><b>Thread-safe</b> mà không cần khối {@code synchronized}
 *       (JVM đảm bảo việc nạp class là atomic).</li>
 *   <li><b>Lazy initialization</b> - instance chỉ được tạo khi
 *       {@link #getInstance()} được gọi lần đầu, không tốn tài nguyên
 *       nếu controller chưa được dùng đến.</li>
 * </ul>
 *
 * <pre>{@code
 * // Cách dùng:
 * DatabaseController db = DatabaseController.getInstance();
 * User user = db.validateLogin(username, password);
 * }</pre>
 *
 * @author Nhóm 17 - CS2043
 * @version 2.0
 */
public class DatabaseController {
    private static final String URL         = "jdbc:mysql://localhost:3306/my_app";
    private static final String DB_USER     = "root";
    private static final String DB_PASSWORD = "12345678";
    private static final Logger LOGGER      = Logger.getLogger(DatabaseController.class.getName());

    /**
     * Constructor private - ngăn không cho tạo instance từ bên ngoài.
     * <p>
     * Đây là yêu cầu bắt buộc của Singleton: nếu constructor public,
     * người dùng có thể {@code new DatabaseController()} bất kỳ lúc nào,
     * phá vỡ tính duy nhất của instance.
     * </p>
     */
    private DatabaseController() {}

    /**
     * Holder class theo Bill Pugh idiom.
     * <p>
     * Class lồng nhau {@code Holder} chỉ được JVM nạp khi
     * {@link #getInstance()} được gọi lần đầu, đảm bảo lazy initialization
     * và thread-safe nhờ cơ chế class loading của JVM.
     * </p>
     */
    private static class Holder {
        private static final DatabaseController INSTANCE = new DatabaseController();
    }

    /**
     * Trả về instance duy nhất của {@code DatabaseController}.
     *
     * @return instance Singleton dùng chung cho toàn ứng dụng
     */
    public static DatabaseController getInstance() {
        return Holder.INSTANCE;
    }

    /**
     * Tạo và trả về một kết nối tới cơ sở dữ liệu MySQL.
     * <p>
     * Mỗi lần gọi sẽ mở một kết nối mới; caller chịu trách nhiệm đóng
     * kết nối (khuyến nghị dùng try-with-resources).
     * </p>
     *
     * @return đối tượng {@link Connection} kết nối tới cơ sở dữ liệu
     * @throws SQLException nếu không thể kết nối tới cơ sở dữ liệu
     */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, DB_USER, DB_PASSWORD);
    }

    /**
     * Xác thực thông tin đăng nhập của người dùng.
     * <p>
     * Kiểm tra tên đăng nhập và mật khẩu trong cơ sở dữ liệu, sau đó trả về
     * đối tượng {@link User} tương ứng với vai trò (Seller, Admin, hoặc Bidder).
     * </p>
     *
     * @param username tên đăng nhập của người dùng
     * @param password mật khẩu của người dùng
     * @return đối tượng {@link User} nếu đăng nhập thành công, {@code null} nếu sai thông tin
     */
    public User validateLogin(String username, String password) {
        String sql = "SELECT * FROM users WHERE username = ? AND password = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            pstmt.setString(2, password);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                String id = rs.getString("uid");
                String email = rs.getString("email");
                String passwordHash = rs.getString("password");
                String role = rs.getString("role");
                LocalDateTime createdAt = rs.getTimestamp("createdAt").toLocalDateTime();

                return switch (role) {
                    case "SELLER" -> new Seller(id, createdAt, username, email, passwordHash, role, new ArrayList<>(), 0.0);
                    case "ADMIN"  -> new Admin(id, createdAt, username, email, passwordHash, role, "STANDARD");
                    default       -> new Bidder(id, createdAt, username, email, passwordHash, role);
                };
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error validating login for user: " + username, e);
        }
        return null;
    }

    /**
     * Thêm một người dùng mới vào cơ sở dữ liệu.
     *
     * @param username tên đăng nhập
     * @param email    địa chỉ email
     * @param password mật khẩu (dạng băm)
     * @param role     vai trò của người dùng (BIDDER, SELLER, ADMIN)
     * @return {@code true} nếu thêm thành công, {@code false} nếu thất bại
     */
    public boolean insertUser(String username, String email, String password, String role) {
        String sql = "INSERT INTO users (uid, username, email, password, role, createdAt) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, UUID.randomUUID().toString());
            pstmt.setString(2, username);
            pstmt.setString(3, email);
            pstmt.setString(4, password);
            pstmt.setString(5, role);
            pstmt.setTimestamp(6, Timestamp.valueOf(LocalDateTime.now()));
            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error inserting user: " + username, e);
        }
        return false;
    }

    /**
     * Kiểm tra xem tên đăng nhập đã tồn tại trong cơ sở dữ liệu hay chưa.
     *
     * @param username tên đăng nhập cần kiểm tra
     * @return {@code true} nếu tên đăng nhập đã tồn tại, {@code false} nếu chưa
     */
    public boolean usernameExists(String username) {
        String sql = "SELECT COUNT(*) FROM users WHERE username = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) return rs.getInt(1) > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error checking if username exists: " + username, e);
        }
        return false;
    }

    /**
     * Cập nhật vai trò của một người dùng (dùng cho chức năng chuyển vai trò
     * Bidder ↔ Seller).
     *
     * @param uid     mã định danh người dùng
     * @param newRole vai trò mới (BIDDER, SELLER, ADMIN)
     * @return {@code true} nếu cập nhật thành công, {@code false} nếu thất bại
     */
    public boolean updateUserRole(String uid, String newRole) {
        String sql = "UPDATE users SET role = ? WHERE uid = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, newRole);
            pstmt.setString(2, uid);
            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error updating role for user: " + uid, e);
        }
        return false;
    }

    /**
     * Lấy toàn bộ danh sách người dùng trong hệ thống.
     * <p>
     * Dùng cho màn hình quản trị viên: hiển thị danh sách user, phục vụ
     * thao tác đình chỉ tài khoản, đổi vai trò, v.v.
     * </p>
     *
     * @return danh sách {@link User} (rỗng nếu lỗi DB hoặc không có user nào)
     */
    public List<User> getAllUsers() {
        List<User> result = new ArrayList<>();
        String sql = "SELECT * FROM users ORDER BY createdAt DESC";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                String id           = rs.getString("uid");
                String username     = rs.getString("username");
                String email        = rs.getString("email");
                String passwordHash = rs.getString("password");
                String role         = rs.getString("role");
                LocalDateTime createdAt = rs.getTimestamp("createdAt").toLocalDateTime();

                User u = switch (role) {
                    case "SELLER" -> new Seller(id, createdAt, username, email, passwordHash, role, new ArrayList<>(), 0.0);
                    case "ADMIN"  -> new Admin(id, createdAt, username, email, passwordHash, role, "STANDARD");
                    default       -> new Bidder(id, createdAt, username, email, passwordHash, role);
                };
                result.add(u);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error loading all users", e);
        }
        return result;
    }

    /**
     * Kiểm tra xem địa chỉ email đã tồn tại trong cơ sở dữ liệu hay chưa.
     *
     * @param email địa chỉ email cần kiểm tra
     * @return {@code true} nếu email đã tồn tại, {@code false} nếu chưa
     */
    public boolean emailExists(String email) {
        String sql = "SELECT COUNT(*) FROM users WHERE email = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, email);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) return rs.getInt(1) > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error checking if email exists: " + email, e);
        }
        return false;
    }
}
