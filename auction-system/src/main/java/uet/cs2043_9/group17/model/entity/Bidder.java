package uet.cs2043_9.group17.model.entity;

import uet.cs2043_9.group17.observer.Observer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Lớp đại diện cho người tham gia đấu giá (Bidder) trong hệ thống.
 * <p>
 * Bidder có thể đặt giá cho các phiên đấu giá, theo dõi lịch sử các lượt đặt giá
 * của bản thân, và nhận thông báo cập nhật khi có thay đổi trên phiên mà họ tham gia
 * (thông qua mẫu thiết kế Observer).
 * </p>
 * <p>
 * Lớp này triển khai {@link Observer}, nghĩa là khi {@link Auction} (Subject)
 * phát thông báo, Bidder sẽ tự động nhận được sự kiện qua phương thức
 * {@link #update(Auction)}.
 * </p>
 *
 * @see User
 * @see Observer
 */
public class Bidder extends User implements Observer {
    private List<BidTransaction> bidHistory;

    /**
     * Khởi tạo một Bidder mới với danh sách lịch sử đặt giá rỗng.
     *
     * @param id           mã định danh duy nhất của Bidder
     * @param createdAt    thời điểm tạo tài khoản
     * @param username     tên đăng nhập
     * @param email        địa chỉ email
     * @param passwordHash mật khẩu đã được băm
     * @param role         vai trò (thông thường là "BIDDER")
     */
    public Bidder(String id, LocalDateTime createdAt, String username, String email,
                  String passwordHash, String role) {
        super(id, createdAt, username, email, passwordHash, role);
        this.bidHistory = new ArrayList<>();
    }

    /**
     * Nhận thông báo từ phiên đấu giá khi có thay đổi trạng thái.
     * <p>
     * Đây là phần triển khai bắt buộc của interface {@link Observer}.
     * Phương thức được {@link Auction#notifyObservers()} gọi tự động
     * mỗi khi có người đặt giá mới, phiên đóng, hoặc thời gian được gia hạn.
     * </p>
     *
     * @param a phiên đấu giá vừa có thay đổi
     */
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

    /**
     * Thêm một giao dịch đặt giá vào lịch sử của Bidder.
     * <p>
     * Phương thức bỏ qua nếu tham số {@code bt} là {@code null}
     * để tránh ghi vào lịch sử các giao dịch không hợp lệ.
     * </p>
     *
     * @param bt giao dịch đặt giá cần thêm vào lịch sử
     */
    public void addBidToHistory(BidTransaction bt) {
        if (bt != null) {
            this.bidHistory.add(bt);
        }
    }

    /**
     * Lấy danh sách lịch sử các lượt đặt giá của Bidder.
     * <p>
     * Danh sách này lưu mọi {@link BidTransaction} mà Bidder đã thực hiện,
     * bao gồm cả các lượt đặt thủ công và auto-bid.
     * </p>
     *
     * @return danh sách lịch sử đặt giá
     */
    public List<BidTransaction> getBidHistory() {
        return bidHistory;
    }

    /**
     * In thông tin tóm tắt của Bidder ra console.
     * <p>
     * Bao gồm: ID, tên đăng nhập, và số lượt bid đã thực hiện.
     * Đây là phần triển khai cụ thể của phương thức trừu tượng
     * {@link Entity#printInfo()}.
     * </p>
     */
    @Override
    public void printInfo() {
        System.out.println("=== Bidder Info ===");
        System.out.println("ID       : " + getId());
        System.out.println("Username : " + getUsername());
        System.out.println("So luot bid da thuc hien: " + bidHistory.size());
    }
}
