package uet.cs2043_9.group17.controller;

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

public class DatabaseController {
    private static final String URL = "jdbc:mysql://localhost:3306/my_app";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "";
    private static final Logger LOGGER = Logger.getLogger(DatabaseController.class.getName());

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, DB_USER, DB_PASSWORD);
    }

    // Dùng cho Login: trả về User đúng subclass dựa vào role, null nếu sai
    public static User validateLogin(String username, String password) {
        String sql = "SELECT * FROM users WHERE username = ? AND passwordHash = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            pstmt.setString(2, password);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                String id = rs.getString("id");
                String email = rs.getString("email");
                String passwordHash = rs.getString("passwordHash");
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

    // Dùng cho Register: thêm user mới vào DB
    public static boolean insertUser(String username, String email, String password, String role) {
        String sql = "INSERT INTO users (id, username, email, passwordHash, role) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, UUID.randomUUID().toString());
            pstmt.setString(2, username);
            pstmt.setString(3, email);
            pstmt.setString(4, password);
            pstmt.setString(5, role);
            return pstmt.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Error inserting user: " + username, e);
        }
        return false;
    }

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