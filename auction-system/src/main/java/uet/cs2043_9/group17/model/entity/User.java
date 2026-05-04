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

    public String getPassword() { return passwordHash; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getRole() { return role; }

    public boolean login(String password) { return passwordHash.equals(password); }
    public void logout() { System.out.println("Logged out"); }
}