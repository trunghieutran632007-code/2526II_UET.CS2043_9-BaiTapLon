package uet.cs2043_9.group17;
import java.time.LocalDateTime;
import java.util.List;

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
class Electronics extends Item{
    private String brand;
    private String model;
    private int warrantyMonths;
    public Electronics(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition) {
        super(id, createdAt, name, description, imageURL, condition);
        this.brand = brand;
        this.model = model;
        this.warrantyMonths = warrantyMonths;
    }
    public String getCategory(){
        return "ELECTRONICS";
    }
    public int getWarrantyMonths() {
        return warrantyMonths;
    }
    public String getBrand() {
        return brand;
    }
    public void printInfo(){
        System.out.println("Thong tin san pham bao gom: ");
        System.out.println("ID: " + getId());
        System.out.println("Name: " + getName());
        System.out.println("Description: " + getDescription());
        System.out.println("Category: " + getCategory());
        System.out.println("Brand: " + getBrand());
        System.out.println("Warranty Months: " + getWarrantyMonths());
    }
}
class Art extends Item{
    private String artist;
    private int year;
    private String medium;
    public Art(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition, String artist, int year, String medium) {
        super(id, createdAt, name, description, imageURL, condition);
        this.artist = artist;
        this.year = year;
        this.medium = medium;
    }
    public String getCategory(){
        return "ART";
    }
    public String getArtist() {
        return artist;
    }
    public String getMedium() {
        return medium;
    }
    public void printInfo(){
        System.out.println("Thong tin san pham bao gom: ");
        System.out.println("ID: " + getId());
        System.out.println("Name: " + getName());
        System.out.println("Description: " + getDescription());
        System.out.println("Category: " + getCategory());
        System.out.println("Artist: " + getArtist());
        System.out.println("Medium: " + getMedium());
    }
}
class Vehicle extends Item{
    private String make;
    private String model;
    private int year;
    private int mileage;
    public Vehicle(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition, String make, String model, int year, int mileage) {
        super(id, createdAt, name, description, imageURL, condition);
        this.make = make;
        this.model = model;
        this.year = year;
        this.mileage = mileage;
    }
    public String getCategory(){
        return "VEHICLE";
    }
    public String getMake() {
        return make;
    }
    public int getYear() {
        return year;
    }
    public int getMileage() {
        return mileage;
    }
    public void printInfo(){
        System.out.println("Thong tin san pham bao gom: ");
        System.out.println("ID: " + getId());
        System.out.println("Name: " + getName());
        System.out.println("Description: " + getDescription());
        System.out.println("Category: " + getCategory());
        System.out.println("Make: " + getMake());
        System.out.println("Year: " + getYear());
        System.out.println("Mileage: " + getMileage());
    }
}

class Seller extends User{
    private List<Item> listedItems;
    private double rating;
    public Seller(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition,List<Item> listedItems, double rating) {
        super(id, createdAt, name, description, imageURL, condition);
        this.listedItems = listedItems;
        this.rating = rating;
    }
}

public class Main1 {
    public static void main(String[] args) {}
}
