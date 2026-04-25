package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;

public class Electronics extends Item{
    private String brand;
    private String model;
    private int warrantyMonths;
    public Electronics(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition,String brand, String model, int warrantyMonths) {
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