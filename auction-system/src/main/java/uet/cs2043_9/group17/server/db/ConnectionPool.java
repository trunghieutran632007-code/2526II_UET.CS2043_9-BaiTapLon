package uet.cs2043_9.group17.server.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Quản lý kết nối tới MySQL phía server.
 * <p>
 * Phiên bản này KHÔNG dùng connection pool thực sự (như HikariCP) — mỗi lần
 * gọi {@link #getConnection()} sẽ mở 1 connection mới. Đủ cho quy mô bài tập
 * lớp (vài chục concurrent request); nếu cần scale có thể thay impl sau mà
 * không phải sửa DAO (DAO chỉ phụ thuộc vào method này).
 * </p>
 * <p>
 * Cấu hình URL/user/password đọc từ system property hoặc env var, fallback về
 * giá trị mặc định trùng với {@code schema.sql}:
 * </p>
 * <ul>
 *   <li>{@code db.url}      / {@code DB_URL}      (mặc định {@value #DEFAULT_URL})</li>
 *   <li>{@code db.user}     / {@code DB_USER}     (mặc định {@value #DEFAULT_USER})</li>
 *   <li>{@code db.password} / {@code DB_PASSWORD} (mặc định {@value #DEFAULT_PASSWORD})</li>
 * </ul>
 */
public final class ConnectionPool {

    public static final String DEFAULT_URL      = "jdbc:mysql://localhost:3306/my_app";
    public static final String DEFAULT_USER     = "root";
    public static final String DEFAULT_PASSWORD = "12345678";

    private final String url;
    private final String user;
    private final String password;

    /**
     * Khởi tạo pool với cấu hình đọc từ system property / env var
     * (xem chi tiết các key ở JavaDoc class).
     * <p>
     * Đây là constructor mặc định mà {@code ServerMain} dùng — đủ để chạy với
     * MySQL local theo {@code schema.sql} mà không cần truyền tham số.
     * </p>
     */
    public ConnectionPool() {
        this(
                resolve("db.url",      "DB_URL",      DEFAULT_URL),
                resolve("db.user",     "DB_USER",     DEFAULT_USER),
                resolve("db.password", "DB_PASSWORD", DEFAULT_PASSWORD)
        );
    }

    /**
     * Khởi tạo pool với URL/user/password tường minh.
     * <p>
     * Hữu ích cho unit test (trỏ về DB tạm) hoặc khi muốn ghi đè cấu hình từ
     * code thay vì biến môi trường.
     * </p>
     *
     * @param url      JDBC URL (vd {@code jdbc:mysql://localhost:3306/my_app})
     * @param user     username DB
     * @param password mật khẩu DB
     */
    public ConnectionPool(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * Mở một {@link Connection} mới tới DB.
     * <p>
     * Mỗi lần gọi là một connection thực sự (không re-use). Caller PHẢI dùng
     * try-with-resources để đảm bảo đóng kết nối — nếu rò rỉ, DB sẽ nhanh
     * chóng đạt giới hạn {@code max_connections} của MySQL.
     * </p>
     *
     * @return kết nối JDBC mới mở
     * @throws SQLException nếu không kết nối được DB (sai credential, DB tắt, ...)
     */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Trả về JDBC URL hiện tại — dùng để in trong log/healthcheck.
     *
     * @return URL đang dùng để mở kết nối
     */
    public String url() { return url; }

    private static String resolve(String sysProp, String envVar, String fallback) {
        String v = System.getProperty(sysProp);
        if (v != null && !v.isBlank()) return v;
        v = System.getenv(envVar);
        if (v != null && !v.isBlank()) return v;
        return fallback;
    }
}
