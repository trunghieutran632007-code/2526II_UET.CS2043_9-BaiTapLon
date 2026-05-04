package uet.cs2043_9.group17.payment;

/**
 * Interface định nghĩa hợp đồng cho dịch vụ thanh toán bên thứ ba.
 * Cho phép tích hợp linh hoạt với các cổng thanh toán như VNPay, Stripe, PayPal, v.v.
 * mà không cần thay đổi logic nghiệp vụ bên trong hệ thống.
 * Nhóm em dự định dùng VNPay.
 */
public interface PaymentService {

    /**
     * Xử lý thanh toán cho người thắng đấu giá.
     * Được gọi khi phiên đấu giá kết thúc và có người chiến thắng.
     *
     * @param userId ID của người dùng cần thanh toán.
     * @param amount Số tiền cần thanh toán (giá thắng cuộc).
     * @return {@code true} nếu thanh toán thành công, {@code false} nếu thất bại.
     */
    boolean processPayment(String userId, double amount);

    /**
     * Hoàn tiền cho người dùng khi phiên đấu giá bị hủy.
     *
     * @param userId ID của người dùng cần hoàn tiền.
     * @param amount Số tiền cần hoàn lại.
     * @return {@code true} nếu hoàn tiền thành công, {@code false} nếu thất bại.
     */
    boolean refund(String userId, double amount);
}
