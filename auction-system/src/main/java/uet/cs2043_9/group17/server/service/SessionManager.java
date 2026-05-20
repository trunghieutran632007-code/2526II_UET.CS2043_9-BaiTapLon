package uet.cs2043_9.group17.server.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Quản lý phiên đăng nhập (session token) phía server.
 * <p>
 * Cấp token sau khi login thành công, dùng để xác thực mọi request REST tiếp theo
 * và message {@code HELLO} qua TCP socket. Token là UUID ngẫu nhiên, lưu in-memory
 * với TTL mặc định 1 giờ.
 * </p>
 * <p>
 * <b>Thread-safe:</b> {@link ConcurrentHashMap} + immutable record cho entry.
 * </p>
 */
public class SessionManager {

    private record Entry(String userId, Instant expiresAt) { }

    private final Duration ttl;
    private final ConcurrentHashMap<String, Entry> tokens = new ConcurrentHashMap<>();
    private final ScheduledExecutorService gc;

    /**
     * Khởi tạo {@code SessionManager} với TTL mặc định 1 giờ.
     * <p>
     * Tương đương {@link #SessionManager(Duration) new SessionManager(Duration.ofHours(1))}.
     * Đây là constructor được {@code ServerMain} dùng — đủ cho quy mô bài tập.
     * </p>
     */
    public SessionManager() {
        this(Duration.ofHours(1));
    }

    /**
     * Khởi tạo {@code SessionManager} với thời gian sống token tuỳ chọn.
     * <p>
     * Đồng thời tạo một thread "session-gc" daemon chạy nền: cứ mỗi 5 phút sẽ
     * quét map và xoá các entry đã hết hạn. Có cả "lazy eviction" tại
     * {@link #verifyToken} (xoá ngay khi gặp token đã hết hạn) — nhưng GC định
     * kỳ vẫn cần để dọn các token mà nobody verify nữa (vd user tắt app mà
     * không logout).
     * </p>
     * <p>
     * Thread GC là daemon nên không cản trở JVM shutdown — không cần gọi
     * tường minh phương thức dừng.
     * </p>
     *
     * @param ttl thời gian sống của mỗi token kể từ lúc cấp (vd {@code Duration.ofMinutes(30)})
     */
    public SessionManager(Duration ttl) {
        this.ttl = ttl;
        this.gc = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "session-gc");
            t.setDaemon(true);
            return t;
        });
        // Quét token hết hạn mỗi 5 phút
        gc.scheduleAtFixedRate(this::evictExpired, 5, 5, TimeUnit.MINUTES);
    }

    /**
     * Cấp token mới cho {@code userId}. Trả về chuỗi UUID không có dấu gạch
     * để client lưu và gửi kèm trong các request sau.
     */
    public String issueToken(String userId) {
        String token = UUID.randomUUID().toString();
        tokens.put(token, new Entry(userId, Instant.now().plus(ttl)));
        return token;
    }

    /**
     * Xác thực token. Trả về {@code userId} nếu hợp lệ và chưa hết hạn,
     * empty nếu token sai hoặc đã hết hạn (đồng thời xóa khỏi map).
     */
    public Optional<String> verifyToken(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        Entry e = tokens.get(token);
        if (e == null) return Optional.empty();
        if (Instant.now().isAfter(e.expiresAt())) {
            tokens.remove(token, e);
            return Optional.empty();
        }
        return Optional.of(e.userId());
    }

    /** Thu hồi 1 token (dùng khi user logout). */
    public void revoke(String token) {
        if (token != null) tokens.remove(token);
    }

    /** Thu hồi toàn bộ token của một user (dùng khi admin đình chỉ tài khoản). */
    public void revokeAllForUser(String userId) {
        tokens.entrySet().removeIf(e -> e.getValue().userId().equals(userId));
    }

    private void evictExpired() {
        Instant now = Instant.now();
        tokens.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt()));
    }

    /** Số token đang hoạt động (dùng cho test / monitoring). */
    public int activeTokenCount() {
        return tokens.size();
    }
}
