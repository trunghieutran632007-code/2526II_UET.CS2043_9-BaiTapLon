package uet.cs2043_9.group17.model.entity;


import java.time.LocalDateTime;
import java.util.List;
/*
Lớp đại diện cho Quản trị viên (Admin) trong hệ thống, kế thừa từ lớp User.
Lớp này cung cấp các quyền hạn đặc biệt như đình chỉ người dùng hoặc hủy phiên đấu giá.
 */
public class Admin extends User {
    private String adminLevel;
    /*
      Hàm khởi tạo đối tượng Admin.
      @param id           Mã định danh duy nhất của Admin.
      @param createdAt    Thời gian tạo tài khoản.
      @param username     Tên đăng nhập.
      @param email        Địa chỉ email.
      @param passwordHash Mã băm của mật khẩu.
      @param role         Vai trò của người dùng
      @param adminLevel   Cấp độ quản trị của Admin
     */
    public Admin(String id, LocalDateTime createdAt,String username, String email,String passwordHash,String role, String adminLevel) {
        super(id, createdAt, username, email, passwordHash, role);
        this.adminLevel = adminLevel;
    }
    /*
     Đình chỉ hoạt động của một người dùng cụ thể trên hệ thống.
     @param u Đối tượng User cần bị đình chỉ.
     */
    public void suspend(User u){
        System.out.println(u);
    }
    /*
    Hủy bỏ một phiên đấu giá.
     @param a Đối tượng Auction đại diện cho phiên đấu giá cần hủy.
     */
    public void cancelAuction(Auction a){
        System.out.println(a);
    }
    /*
     Lấy danh sách tất cả các phiên đấu giá trên hệ thống.
     @return Danh sách các phiên đấu giá (hiện tại trả về null).
     */
    public List<Auction> viewAuctions(){
        return null;
    }
    public String getAdminLevel() {
        return adminLevel;
    }
    @Override
    public void printInfo(){
        System.out.println("Admin Level: "+adminLevel);
    }
    @Override
    public String getRole(){
        return "Admin";
    }
}