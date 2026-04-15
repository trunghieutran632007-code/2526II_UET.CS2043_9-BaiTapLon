package uet.cs2043_9.group17;

import java.time.LocalDateTime;

public abstract class User extends Entity{
    private String username;
    private String email;
    private String passwordHash;
    private String role;
    public User(String id, LocalDateTime createdAt, String username, String email, String passwordHash, String role) {
        super(id,createdAt);
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }
    public String getRole() {
        return role;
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