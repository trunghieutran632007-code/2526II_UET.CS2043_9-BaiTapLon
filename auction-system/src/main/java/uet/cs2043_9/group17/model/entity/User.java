package uet.cs2043_9.group17.model.entity;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;

public abstract class User extends Entity {
    String url = "jdbc:mysql://localhost:3306/my_app";
    String dbUser = "root";

    private String username;
    private String email;
    private String passwordHash;
    private String role;

    public User(String id, LocalDateTime createdAt, String username, String email, String passwordHash, String role) {
        super(id, createdAt);
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role; // BUG FIX: trước đây bị thiếu dòng này
    }

    protected void AddToDataBase(User user) {
        // FIX: SQL trước có 3 cột nhưng 4 dấu ?, giờ thêm id và role cho đủ
        String sql = "INSERT INTO users (id, username, email, passwordHash, role) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DriverManager.getConnection(url, dbUser, "");
             PreparedStatement statement = conn.prepareStatement(sql)) {

            statement.setString(1, user.getId());
            statement.setString(2, user.getUsername());
            statement.setString(3, user.getEmail());
            statement.setString(4, user.getPassword());
            statement.setString(5, user.getRole());

            int rowsInserted = statement.executeUpdate();
            if (rowsInserted > 0) {
                System.out.println("Đã lưu user vào database thành công!");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public String getPassword() { return passwordHash; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getRole() { return role; }

    public boolean login(String password) { return passwordHash.equals(password); }
    public void logout() { System.out.println("Logged out"); }
}