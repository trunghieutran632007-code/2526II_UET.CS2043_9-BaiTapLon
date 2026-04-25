package uet.cs2043_9.group17.model.entity;

import uet.cs2043_9.group17.observer.Observer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Bidder extends User implements Observer {
    private double walletBalance;
    private List<BidTransaction> bidHistory;

    // Constructer
    public Bidder(String id, LocalDateTime createdAt, String username, String email,
                  String passwordHash, String role, double walletBalance) {
        super(id, createdAt, username, email, passwordHash, role);
        this.walletBalance = walletBalance;
        this.bidHistory = new ArrayList<>();
    }

    // Observer: nhan thong bao khi phien dau gia co thay doi
    @Override
    public void update(Auction a) {
        System.out.println("[Thong bao] Bidder " + getUsername()
                + " - Phien dau gia da cap nhat. Trang thai hien tai: " + a.getStatus());
    }

    // Dat gia cho mot phien dau gia
    public boolean placeBid(Auction a, double amt) {
        if (a == null) {
            System.out.println("Phien dau gia khong ton tai");
            return false;
        }
        if (amt <= 0) {
            System.out.println("Gia dat cuoc phai lon hon 0");
            return false;
        }
        if (amt > walletBalance) {
            System.out.println("So du trong vi khong du de dat cuoc");
            return false;
        }
        // goi sang Auction de xu ly logic dat gia
        return a.placeBid(this, amt);
    }

    // Nap tien vao vi
    public void deposit(double amount) {
        if (amount <= 0) {
            System.out.println("So tien nap phai lon hon 0");
            return;
        }
        this.walletBalance += amount;
        System.out.println("Da nap " + amount + " vao vi. So du hien tai: " + this.walletBalance);
    }

    // Rut tien tu vi
    public boolean withdraw(double amount) {
        if (amount <= 0) {
            System.out.println("So tien rut phai lon hon 0");
            return false;
        }
        if (amount > walletBalance) {
            System.out.println("So du khong du de rut");
            return false;
        }
        this.walletBalance -= amount;
        System.out.println("Da rut " + amount + ". So du hien tai: " + this.walletBalance);
        return true;
    }

    // Them mot giao dich vao lich su bid
    public void addBidToHistory(BidTransaction bt) {
        if (bt != null) {
            this.bidHistory.add(bt);
        }
    }

    // Getter / Setter
    public double getWalletBalance() {
        return walletBalance;
    }

    public void setWalletBalance(double walletBalance) {
        this.walletBalance = walletBalance;
    }

    public List<BidTransaction> getBidHistory() {
        return bidHistory;
    }

    @Override
    public void printInfo() {
        System.out.println("=== Bidder Info ===");
        System.out.println("ID       : " + getId());
        System.out.println("Username : " + getUsername());
        System.out.println("Wallet   : " + walletBalance);
        System.out.println("So luot bid da thuc hien: " + bidHistory.size());
    }

//    @Override
//    public String getRole() {
//        return "Bidder";
//    }
}
