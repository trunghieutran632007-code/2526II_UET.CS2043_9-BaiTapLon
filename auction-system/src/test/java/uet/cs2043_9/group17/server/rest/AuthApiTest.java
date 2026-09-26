package uet.cs2043_9.group17.server.rest;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import uet.cs2043_9.group17.model.entity.Admin;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.dao.UserDAO;
import uet.cs2043_9.group17.server.service.SessionManager;
import uet.cs2043_9.group17.server.util.Dto;
import uet.cs2043_9.group17.server.util.Json;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test cho {@code POST /auth/register}, chạy trên {@link RestServer} thật (cổng ngẫu nhiên)
 * với {@link UserDAO} giả lập trong bộ nhớ.
 * <p>
 * Tái hiện lỗi leo thang đặc quyền: trước đây server lấy nguyên {@code role} từ request,
 * nên chỉ cần gửi {@code "role":"ADMIN"} là có tài khoản Admin — client chỉ cho chọn
 * BIDDER/SELLER nhưng ai cũng có thể gọi thẳng API.
 * </p>
 */
class AuthApiTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final InMemoryUserDAO USERS = new InMemoryUserDAO();
    private static RestServer server;
    private static String base;

    @BeforeAll
    static void startServer() throws IOException {
        SessionManager sessions = new SessionManager();
        server = new RestServer(0);
        new AuthApi(USERS, sessions).register(server);
        new AdminApi(USERS, sessions).register(server);
        server.start();
        base = "http://localhost:" + server.boundPort();
    }

    @AfterAll
    static void stopServer() {
        server.shutdown();
    }

    @BeforeEach
    void clearUsers() {
        USERS.clear();
    }

    @Test
    @DisplayName("Chuỗi tấn công: đăng ký role ADMIN → đăng nhập → gọi API admin đều thất bại")
    void selfRegisteredAdmin_cannotReachAdminApi() throws Exception {
        HttpResponse<String> reg = post("/auth/register", registerBody("mallory", "ADMIN"), null);
        assertEquals(400, reg.statusCode(), "Server phải từ chối role ADMIN: " + reg.body());

        HttpResponse<String> login = post("/auth/login",
                "{\"username\":\"mallory\",\"password\":\"pw\"}", null);
        assertEquals(401, login.statusCode(), "Tài khoản không được tạo nên không đăng nhập được");

        String token = login.statusCode() == 200
                ? Json.parse(login.body(), Dto.LoginResponse.class).token() : null;
        HttpResponse<String> admin = get("/admin/users", token);
        assertNotEquals(200, admin.statusCode(), "Không được truy cập API admin");
    }

    @ParameterizedTest(name = "role = \"{0}\" → 400")
    @ValueSource(strings = {"ADMIN", "admin", " Admin ", "SUPER_ADMIN", "HACKER"})
    @DisplayName("Mọi role ngoài BIDDER/SELLER đều bị từ chối và không được lưu")
    void register_nonSelfServiceRole_isRejected(String role) throws Exception {
        HttpResponse<String> resp = post("/auth/register", registerBody("eve", role), null);

        assertEquals(400, resp.statusCode(), resp.body());
        assertFalse(USERS.usernameExists("eve"), "Không được insert user khi role không hợp lệ");
    }

    @ParameterizedTest(name = "role = \"{0}\" → lưu thành {1}")
    @CsvSource({"BIDDER, BIDDER", "seller, SELLER", "' Seller ', SELLER"})
    @DisplayName("BIDDER/SELLER (không phân biệt hoa thường) vẫn đăng ký bình thường")
    void register_selfServiceRole_isAccepted(String role, String expected) throws Exception {
        HttpResponse<String> resp = post("/auth/register", registerBody("alice", role), null);

        assertEquals(201, resp.statusCode(), resp.body());
        assertEquals(expected, Json.parse(resp.body(), Dto.UserDto.class).role());
        assertEquals(expected, USERS.findByUsername("alice").orElseThrow().getRole());
    }

    @Test
    @DisplayName("Không truyền role → mặc định BIDDER")
    void register_withoutRole_defaultsToBidder() throws Exception {
        HttpResponse<String> resp = post("/auth/register",
                "{\"username\":\"bob\",\"email\":\"bob@x.com\",\"password\":\"pw\"}", null);

        assertEquals(201, resp.statusCode(), resp.body());
        assertInstanceOf(Bidder.class, USERS.findByUsername("bob").orElseThrow());
    }

    // ===== helpers =====

    private static String registerBody(String username, String role) {
        return "{\"username\":\"" + username + "\",\"email\":\"" + username + "@x.com\","
                + "\"password\":\"pw\",\"role\":\"" + role + "\"}";
    }

    private static HttpResponse<String> post(String path, String json, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) b.header("X-Auth-Token", token);
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).GET();
        if (token != null) b.header("X-Auth-Token", token);
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    /**
     * {@link UserDAO} trong bộ nhớ, mô phỏng đúng hành vi của {@code UserDAOJdbc} ở những
     * điểm liên quan tới lỗi: lưu nguyên chuỗi role mà entity mang theo, và khi đọc lên
     * thì chọn subclass (Admin/Seller/Bidder) theo cột role — giống {@code mapUser}.
     */
    static final class InMemoryUserDAO implements UserDAO {

        /** Một dòng của bảng {@code users}. */
        private record Row(String uid, String username, String email, String password,
                           String role, LocalDateTime createdAt, boolean suspended) { }

        private final Map<String, Row> rows = new ConcurrentHashMap<>();

        void clear() { rows.clear(); }

        private static User toUser(Row r) {
            User u = switch (r.role().toUpperCase()) {
                case "SELLER" -> new Seller(r.uid(), r.createdAt(), r.username(), r.email(),
                        r.password(), r.role(), new ArrayList<>(), 0.0);
                case "ADMIN"  -> new Admin(r.uid(), r.createdAt(), r.username(), r.email(),
                        r.password(), r.role(), "STANDARD");
                default       -> new Bidder(r.uid(), r.createdAt(), r.username(), r.email(),
                        r.password(), r.role());
            };
            u.setSuspended(r.suspended());
            return u;
        }

        private Optional<Row> rowWhere(java.util.function.Predicate<Row> p) {
            return rows.values().stream().filter(p).findFirst();
        }

        @Override
        public Optional<User> findById(String uid) {
            return Optional.ofNullable(rows.get(uid)).map(InMemoryUserDAO::toUser);
        }

        @Override
        public Optional<User> findByUsername(String username) {
            return rowWhere(r -> r.username().equals(username)).map(InMemoryUserDAO::toUser);
        }

        @Override
        public Optional<User> validateLogin(String username, String rawPassword) {
            return rowWhere(r -> r.username().equals(username) && r.password().equals(rawPassword))
                    .map(InMemoryUserDAO::toUser);
        }

        @Override
        public boolean insert(User user, String rawPassword) {
            rows.put(user.getId(), new Row(user.getId(), user.getUsername(), user.getEmail(),
                    rawPassword, user.getRole(), user.getCreatedAt(), false));
            return true;
        }

        @Override
        public boolean updateRole(String uid, String newRole) {
            return rows.computeIfPresent(uid, (k, r) -> new Row(r.uid(), r.username(), r.email(),
                    r.password(), newRole, r.createdAt(), r.suspended())) != null;
        }

        @Override
        public boolean setSuspended(String uid, boolean suspended) {
            return rows.computeIfPresent(uid, (k, r) -> new Row(r.uid(), r.username(), r.email(),
                    r.password(), r.role(), r.createdAt(), suspended)) != null;
        }

        @Override
        public List<User> findAll() {
            return rows.values().stream().map(InMemoryUserDAO::toUser).toList();
        }

        @Override
        public boolean usernameExists(String username) {
            return rowWhere(r -> r.username().equals(username)).isPresent();
        }

        @Override
        public boolean emailExists(String email) {
            return rowWhere(r -> r.email().equals(email)).isPresent();
        }
    }
}
