package uet.cs2043_9.group17.payment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Triển khai {@link PaymentService} cho cổng thanh toán VNPay.
 * <p>
 * Tham khảo tài liệu sandbox VNPay: build URL thanh toán gồm các trường
 * bắt buộc (vnp_Version, vnp_Command, vnp_TmnCode, vnp_Amount, vnp_CurrCode,
 * vnp_TxnRef, vnp_OrderInfo, vnp_OrderType, vnp_Locale, vnp_ReturnUrl,
 * vnp_IpAddr, vnp_CreateDate), ký HMAC-SHA512 toàn bộ tham số đã sort theo
 * tên, cuối cùng đính kèm chữ ký {@code vnp_SecureHash}.
 * </p>
 * <p>
 * <b>Lưu ý nhóm:</b> {@link #TMN_CODE} và {@link #HASH_SECRET} hiện là
 * placeholder. Sau khi nhóm đăng ký tài khoản merchant trên
 * <a href="https://sandbox.vnpayment.vn/devreg/">sandbox VNPay</a>,
 * thay 2 hằng số này bằng credentials thật. Endpoint sandbox + return URL
 * cũng nên đổi sang địa chỉ server khi đã có kiến trúc Client-Server.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class VnpayPaymentService implements PaymentService {

    /** Mã merchant — nhận từ VNPay khi đăng ký sandbox/production. */
    private static final String TMN_CODE = "DEMO0001";

    /** Khoá bí mật ký HMAC — KHÔNG được commit lên public repo trong production. */
    private static final String HASH_SECRET = "DEMOSECRETKEYFROMVNPAY";

    /** Endpoint sandbox; production là {@code https://pay.vnpay.vn/vpcpay.html}. */
    private static final String PAY_URL = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";

    /**
     * URL VNPay sẽ redirect sau khi user hoàn tất giao dịch.
     * Hiện trỏ vào localhost; khi có server thật, đổi sang URL public.
     */
    private static final String RETURN_URL = "http://localhost:8080/vnpay-return";

    private static final DateTimeFormatter VNP_DT_FMT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final Logger LOGGER = Logger.getLogger(VnpayPaymentService.class.getName());

    /**
     * Xây dựng URL thanh toán VNPay sandbox cho một giao dịch.
     * <p>
     * Quy trình theo tài liệu chính thức:
     * </p>
     * <ol>
     *   <li>Đặt các tham số bắt buộc vào {@link TreeMap} (auto-sort theo key).</li>
     *   <li>Encode value bằng URL-encoding (US_ASCII), build chuỗi key=value&amp;... cho hash.</li>
     *   <li>Ký HMAC-SHA512 chuỗi trên với {@link #HASH_SECRET}.</li>
     *   <li>Ghép {@code vnp_SecureHash} vào cuối query string.</li>
     * </ol>
     *
     * @param orderId   mã đơn hàng nội bộ — sẽ trở thành {@code vnp_TxnRef}
     * @param amountVnd số tiền (VNĐ); VNPay yêu cầu nhân thêm 100 trước khi truyền
     * @param orderInfo mô tả ngắn của đơn hàng (sẽ hiện trên trang VNPay)
     * @param ipAddr    IP client thực hiện giao dịch
     * @return URL đầy đủ trỏ về cổng thanh toán VNPay
     */
    public String buildPaymentUrl(String orderId, long amountVnd, String orderInfo, String ipAddr) {
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version",   "2.1.0");
        params.put("vnp_Command",   "pay");
        params.put("vnp_TmnCode",   TMN_CODE);
        params.put("vnp_Amount",    String.valueOf(amountVnd * 100L));
        params.put("vnp_CurrCode",  "VND");
        params.put("vnp_TxnRef",    orderId);
        params.put("vnp_OrderInfo", orderInfo);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale",    "vn");
        params.put("vnp_ReturnUrl", RETURN_URL);
        params.put("vnp_IpAddr",    ipAddr);
        params.put("vnp_CreateDate", LocalDateTime.now().format(VNP_DT_FMT));

        StringBuilder hashData = new StringBuilder();
        StringBuilder query    = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> e : params.entrySet()) {
            String encVal = URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII);
            if (!first) {
                hashData.append('&');
                query.append('&');
            }
            hashData.append(e.getKey()).append('=').append(encVal);
            query.append(e.getKey()).append('=').append(encVal);
            first = false;
        }

        String secureHash = hmacSha512(HASH_SECRET, hashData.toString());
        query.append("&vnp_SecureHash=").append(secureHash);

        return PAY_URL + "?" + query;
    }

    /**
     * Xác nhận giao dịch hợp lệ với VNPay.
     * <p>
     * Trong impl đầy đủ, method này sẽ gọi VNPay Query API ({@code /merchant_webapi/api/transaction})
     * để kiểm tra trạng thái giao dịch theo {@code vnp_TxnRef}. Hiện tại — vì
     * chưa có server và chưa có tài khoản merchant — chỉ log + return true để
     * pipeline UI chạy được.
     * </p>
     *
     * @param userId mã người dùng cần xác nhận
     * @param amount số tiền giao dịch
     * @return {@code true} nếu xác nhận thành công
     */
    @Override
    public boolean processPayment(String userId, double amount) {
        LOGGER.log(Level.INFO,
                "[VNPay] Xác nhận thanh toán: user={0} amount={1}",
                new Object[]{userId, amount});
        return true;
    }

    /**
     * Hoàn tiền cho người dùng (chưa triển khai — placeholder).
     * <p>
     * VNPay có API refund riêng, yêu cầu thêm tham số {@code vnp_TransactionType=02/03}.
     * Khi cần dùng, tham khảo tài liệu sandbox.
     * </p>
     */
    @Override
    public boolean refund(String userId, double amount) {
        LOGGER.log(Level.WARNING,
                "[VNPay] Refund chưa triển khai: user={0} amount={1}",
                new Object[]{userId, amount});
        return false;
    }

    /**
     * Ký HMAC-SHA512 chuỗi {@code data} với khoá {@code key}, trả về hex chữ thường.
     */
    private String hmacSha512(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            byte[] hmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hmac.length * 2);
            for (byte b : hmac) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception ex) {
            throw new RuntimeException("Lỗi ký HMAC-SHA512: " + ex.getMessage(), ex);
        }
    }
}
