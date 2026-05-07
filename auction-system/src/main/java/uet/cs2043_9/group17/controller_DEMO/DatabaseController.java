package uet.cs2043_9.group17.controller_DEMO;

import uet.cs2043_9.group17.model.entity.Admin;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.logging.Level;

/**
 * Lớp điều khiển cơ sở dữ liệu.
 * <p>
 * Cung cấp các phương thức tĩnh để kết nối và thao tác với cơ sở dữ liệu MySQL,
 * bao gồm xác thực đăng nhập, thêm người dùng mới, và kiểm tra trùng lặp tài khoản.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class DatabaseController {
    private static final String URL = "jdbc:mysql://localhost:3306/my_app";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "12345678";
    private static final Logger LOGGER = Logger.getLogger(DatabaseController.class.getName());

    /**
     * Tạo và trả về một kết nối tới cơ sở dữ liệu MySQL.
     *
     * @return đối tượng {@link Connection} kết nối tới cơ sở dữ liệu
     * @throws SQLException nếu không thể kết nối tới cơ sở dữ liệu
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, DB_USER, DB_PASSWORD);
    }

    /**
     * Xác thực thông tin đăng nhập của người dùng.
     * <p>
     * Kiểm tra tên đăng nhập và mật khẩu trong cơ sở dữ liệu,
     * sau đó trả về đối tượng {@link User} tương ứng với vai trò
     * (Seller, Admin, hoặc Bidder).
     * </p>
     *
     * @param username tên đăng nhập của người dùng
     * @param password mật khẩu của người dùng
     * @return đối tượng {@link User} nếu đăng nhập thành công, {@code null} nếu sai thông tin
     */
    public static User validateLogin(String username, String password) {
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
    public static boolean insertUser(String username, String email, String password, String role) {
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
    public static boolean usernameExists(String username) {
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
     * Kiểm tra xem địa chỉ email đã tồn tại trong cơ sở dữ liệu hay chưa.
     *
     * @param email địa chỉ email cần kiểm tra
     * @return {@code true} nếu email đã tồn tại, {@code false} nếu chưa
     */
    public static boolean updateUserRole(String uid, String newRole) {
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

    public static boolean emailExists(String email) {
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