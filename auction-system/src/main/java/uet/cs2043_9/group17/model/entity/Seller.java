package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Seller extends User {
    private List<Item> listedItems;
    private double rating;

    public Seller(String id, LocalDateTime createdAt, String username, String email,
                  String passwordHash, String role, List<Item> listedItems, double rating) {
        super(id, createdAt, username, email, passwordHash, role);
        this.listedItems = (listedItems != null) ?  listedItems : new ArrayList<>();
        this.rating = rating;
    }

    public void listItems(Item item) {
        listedItems.add(item);
    }

    public void removeItem(Item item) {
        listedItems.remove(item);
    }

    public double getRating() {
        return rating;
    }

    public void printInfo() {
    }

    public String getRole() {
        return "Seller";
    }

    public Auction createAuction(Item item, double startPrice, double reservePrice,
                                 LocalDateTime startTime, LocalDateTime endTime) {
        // 1. Validate cac tham so dau vao
        if (item == null) {
            System.out.println("Khong the tao phien dau gia: Item khong hop le");
            return null;
        }
        if (startPrice < 0 || reservePrice < 0) {
            System.out.println("Khong the tao phien dau gia: Gia phai >= 0");
            return null;
        }
        if (reservePrice < startPrice) {
            System.out.println("Khong the tao phien dau gia: Gia san (reserve) phai >= gia khoi diem");
            return null;
        }
        if (startTime == null || endTime == null) {
            System.out.println("Khong the tao phien dau gia: Thoi gian khong hop le");
            return null;
        }
        if (!endTime.isAfter(startTime)) {
            System.out.println("Khong the tao phien dau gia: Thoi gian ket thuc phai sau thoi gian bat dau");
            return null;
        }

        // 2. Seller phai giu item nay trong danh sach cua minh
        if (listedItems != null && !listedItems.contains(item)) {
            listedItems.add(item);
        }

        // 3. Sinh id duy nhat cho phien dau gia
        String auctionId = UUID.randomUUID().toString();

        // 4. Tao va tra ve phien dau gia moi
        return new Auction(auctionId, startPrice, reservePrice, startTime, endTime);
    }
}