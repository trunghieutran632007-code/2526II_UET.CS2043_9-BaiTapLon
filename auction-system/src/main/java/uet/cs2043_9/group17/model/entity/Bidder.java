package uet.cs2043_9.group17.model.entity;

import uet.cs2043_9.group17.observer.Observer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Bidder extends User implements Observer {
    private List<BidTransaction> bidHistory;

    public Bidder(String id, LocalDateTime createdAt, String username, String email,
                  String passwordHash, String role) {
        super(id, createdAt, username, email, passwordHash, role);
        this.bidHistory = new ArrayList<>();
    }

    // Observer: nhan thong bao khi phien dau gia co thay doi
    @Override
    public void update(Auction a) {
        System.out.println("[Thong bao] Bidder " + getUsername()
                + " - Phien dau gia da cap nhat. Trang thai hien tai: " + a.getStatus());
    }

    /**
     * Đặt giá cho một phiên đấu giá.
     * Việc kiểm tra và xử lý thanh toán được uỷ quyền cho dịch vụ thanh toán bên thứ ba.
     *
     * @param a   Phiên đấu giá muốn tham gia.
     * @param amt Số tiền muốn đặt.
     * @return {@code true} nếu đặt giá thành công, {@code false} nếu thất bại.
     */
    public boolean placeBid(Auction a, double amt) {
        if (a == null) {
            System.out.println("Phien dau gia khong ton tai");
            return false;
        }
        if (amt <= 0) {
            System.out.println("Gia dat cuoc phai lon hon 0");
            return false;
        }
        return a.placeBid(this, amt);
    }

    public void addBidToHistory(BidTransaction bt) {
        if (bt != null) {
            this.bidHistory.add(bt);
        }
    }

    public List<BidTransaction> getBidHistory() {
        return bidHistory;
    }

    @Override
    public void printInfo() {
        System.out.println("=== Bidder Info ===");
        System.out.println("ID       : " + getId());
        System.out.println("Username : " + getUsername());
        System.out.println("So luot bid da thuc hien: " + bidHistory.size());
    }
}
