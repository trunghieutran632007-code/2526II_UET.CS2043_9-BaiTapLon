package uet.cs2043_9.group17.payment;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests cho {@link VnpayPaymentService}.
 * <p>
 * Không gọi mạng — chỉ kiểm tra URL builder + signature có đầy đủ tham số bắt
 * buộc theo specs sandbox VNPay.
 * </p>
 */
class VnpayPaymentServiceTest {

    @Test
    @DisplayName("buildPaymentUrl: kết quả chứa endpoint sandbox + đủ field bắt buộc")
    void buildPaymentUrl_containsRequiredFields() {
        VnpayPaymentService svc = new VnpayPaymentService();
        String url = svc.buildPaymentUrl("ORDER-1", 1_000_000L, "Test order", "127.0.0.1");

        assertNotNull(url);
        assertTrue(url.startsWith("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?"),
                "URL phải trỏ vào endpoint sandbox VNPay");

        Map<String, String> q = parseQuery(url);
        // Các field VNPay yêu cầu phải có mặt
        for (String key : new String[]{
                "vnp_Version", "vnp_Command", "vnp_TmnCode", "vnp_Amount",
                "vnp_CurrCode", "vnp_TxnRef", "vnp_OrderInfo", "vnp_OrderType",
                "vnp_Locale", "vnp_ReturnUrl", "vnp_IpAddr", "vnp_CreateDate",
                "vnp_SecureHash"
        }) {
            assertTrue(q.containsKey(key), "URL thiếu field: " + key);
        }
    }

    @Test
    @DisplayName("buildPaymentUrl: amount được nhân 100 theo specs VNPay")
    void buildPaymentUrl_amountMultipliedBy100() {
        VnpayPaymentService svc = new VnpayPaymentService();
        String url = svc.buildPaymentUrl("ORDER-2", 2_500_000L, "X", "127.0.0.1");
        Map<String, String> q = parseQuery(url);
        assertEquals("250000000", q.get("vnp_Amount"),
                "VNPay yêu cầu amount * 100");
    }

    @Test
    @DisplayName("buildPaymentUrl: vnp_SecureHash là chuỗi hex 128 ký tự (HMAC-SHA512)")
    void buildPaymentUrl_secureHashIsHmacSha512() {
        VnpayPaymentService svc = new VnpayPaymentService();
        String url = svc.buildPaymentUrl("ORDER-3", 500_000L, "Y", "127.0.0.1");
        Map<String, String> q = parseQuery(url);
        String hash = q.get("vnp_SecureHash");
        assertNotNull(hash);
        assertEquals(128, hash.length(), "HMAC-SHA512 hex phải dài 128 ký tự");
        assertTrue(hash.matches("[0-9a-f]+"), "Hash phải là hex lowercase");
    }

    @Test
    @DisplayName("processPayment: trả về true (skeleton — chưa gọi VNPay Query API thật)")
    void processPayment_skeletonReturnsTrue() {
        PaymentService svc = new VnpayPaymentService();
        assertTrue(svc.processPayment("user-1", 1_000_000));
    }

    @Test
    @DisplayName("refund: chưa implement, trả về false để báo không khả thi")
    void refund_notImplementedReturnsFalse() {
        PaymentService svc = new VnpayPaymentService();
        assertFalse(svc.refund("user-1", 1_000_000));
    }

    /** Parse query string → map, KHÔNG decode (đủ cho assertion). */
    private static Map<String, String> parseQuery(String url) {
        Map<String, String> out = new HashMap<>();
        URI uri = URI.create(url);
        String raw = uri.getRawQuery();
        if (raw == null) return out;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) out.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
        return out;
    }
}
