package uet.cs2043_9.group17;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;

public abstract class User extends Entity{
    String url = "jdbc:mysql://localhost:3306/my_app";
    String users = "root";

    private String username;
    private String email;
    private String passwordHash;
    private String role;
    public User(String id, LocalDateTime createdAt, String username, String email, String passwordHash, String role) {
        super(id,createdAt);
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
    }
    protected void AddToDataBase(User user){
        try (Connection conn = DriverManager.getConnection(url, users, "")) {

            String sql = "INSERT INTO Users (username, email, passwordHash) VALUES (?, ?, ?, ?)";

            // Dùng PreparedStatement để bảo mật và tránh lỗi định dạng
            PreparedStatement statement = conn.prepareStatement(sql);
            statement.setString(1, user.getId());
            statement.setString(2, user.getName());
            statement.setString(3, user.getEmail());
            statement.setString(4,user.getPassword());
            int rowsInserted = statement.executeUpdate();
            if (rowsInserted > 0) {
                System.out.println("Đã lưu user vào database thành công!");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public String getPassword() {
        return passwordHash;
    }

    private String getName() {
        return username;
    }

    public String getEmail() {
        return email;
    }
    public boolean login(String password){
        return passwordHash.equals(password);
    }
    public void logout(){
        System.out.println("Logged out");}
    //public abstract void printInfo();

    public String getUsername() {
        return username;
    }
}