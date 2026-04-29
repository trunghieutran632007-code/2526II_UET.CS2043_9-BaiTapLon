package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;

public class Vehicle extends Item{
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
    public String getModel() {
        return model;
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
        System.out.println("Model: " + getModel());
        System.out.println("Year: " + getYear());
        System.out.println("Mileage: " + getMileage());
    }
}