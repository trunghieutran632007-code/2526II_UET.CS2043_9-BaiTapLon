package uet.cs2043_9.group17;


import java.time.LocalDateTime;
import java.util.List;

public class Admin extends User {
    private String adminLevel;
    public Admin(String id, LocalDateTime createdAt,String username, String email,String passwordHash,String role, String adminLevel) {
        super(id, createdAt, username, email, passwordHash, role);
        this.adminLevel = adminLevel;
    }
    public void suspendUser(User u){
        System.out.println(u);
    }
    public void cancelAuction(Auction a){
        System.out.println(a);
    }
    public List<Auction> viewAllAuctions(){
        return null;
    }
    public String getAdminLevel() {
        return adminLevel;
    }
    public void printInfo(){
        System.out.println("Admin Level: "+adminLevel);
    }
    public String getRole(){
        return "Admin";
    }
}