package uet.cs2043_9.group17;

import uet.cs2043_9.group17.model.entity.Entity;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
/**
 Lớp trừu tượng đại diện cho Người dùng (User) trong hệ thống, kế thừa từ Entity.
 Quản lý thông tin tài khoản, xác thực đăng nhập và giao tiếp với cơ sở dữ liệu.
 */
public abstract class User extends Entity {
    String url = "jdbc:mysql://localhost:3306/my_app";
    String users = "root";
    private String username;
    private String email;
    private String passwordHash;
    private String role;
    /**
     Hàm khởi tạo đối tượng User.
     @param id           Mã định danh duy nhất của người dùng.
     @param createdAt    Thời gian tạo tài khoản.
     @param username     Tên đăng nhập.
     @param email        Địa chỉ email.
     @param passwordHash Mã băm của mật khẩu.
     @param role         Vai trò của người dùng (ví dụ: Admin, Bidder, Seller).
     */
    public User(String id, LocalDateTime createdAt, String username, String email, String passwordHash, String role) {
        super(id,createdAt);
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }
    protected void AddToDataBase(User user){
        try (Connection conn = DriverManager.getConnection(url, users, "")) {

            String sql = "INSERT INTO Users (id,username, email, passwordHash) VALUES (?, ?, ?, ?)";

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
    //Các hàm getter
    public String getPassword() {
        return passwordHash;
    }

    private String getName() {
        return username;
    }

    public String getEmail() {
        return email;
    }
    /**
     Xác thực thông tin đăng nhập của người dùng.
     @param password Mật khẩu người dùng nhập vào cần kiểm tra.
     @return true nếu mật khẩu khớp với mã băm, ngược lại trả về false.
     */
    public boolean login(String password){
        return passwordHash.equals(password);
    }
    /**
     Đăng xuất người dùng khỏi hệ thống.
     */
    public void logout(){
        System.out.println("Logged out");}
    public abstract void printInfo();
    public String getUsername() {
        return username;
    }
    //Phương thức trừu tượng yêu cầu các lớp con trả về vai trò cụ thể của mình.
    public abstract String getRole();
}