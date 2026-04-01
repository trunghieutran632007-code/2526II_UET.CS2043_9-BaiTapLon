package uet.cs2043_9.group17;

import javafx.application.Application;
import javafx.stage.Stage;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
import java.time.LocalDateTime;

abstract class Entity {
    private String id;
    private LocalDateTime createdAt;
    public Entity(String id, LocalDateTime createdAt) {
        this.id = id;
        this.createdAt = LocalDateTime.now();
    }
    public String getId() {
        return id;
    }
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    public abstract void printInfo();
}
abstract class User extends Entity{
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
    public abstract void printInfo();
}
abstract class Item extends Entity{
    private String name;
    private String description;
    private String imageUrl;
    private String condition;
    public Item(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition) {
        super(id,createdAt);
        this.name = name;
        this.description = description;
        this.imageUrl = imageURL;
        this.condition = condition;
    }
    public String getCategory(){return "";}
    public String getDescription() {
        return this.description;
    }
    public String getName() {
        return name;
    }
    public abstract void printInfo();
}
public class Main extends Application {
    static void main() {
         launch();
    }
    @Override
    public void start(Stage stage) throws Exception {
        stage.show();
    }
}

