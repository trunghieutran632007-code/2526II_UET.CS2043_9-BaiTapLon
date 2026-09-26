package uet.cs2043_9.group17.server.rest;

import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.dao.UserDAO;
import uet.cs2043_9.group17.server.service.SessionManager;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

/**
 * Endpoint xác thực và đăng ký tài khoản.
 * <ul>
 *   <li>{@code POST /auth/login}    — body: {username, password} → trả {token, user}</li>
 *   <li>{@code POST /auth/register} — body: {username, email, password, role} → trả 201, 400 hoặc 409</li>
 *   <li>{@code POST /auth/logout}   — header {@code X-Auth-Token} → revoke token</li>
 * </ul>
 */
public class AuthApi {

    /**
     * Các role được phép tự đăng ký. ADMIN cố ý không có ở đây: tài khoản Admin chỉ
     * được tạo từ seed DB ({@code schema.sql}) hoặc do Admin khác cấp qua
     * {@code POST /admin/users/{id}/role}. Không được tin vào việc client chỉ cho chọn
     * BIDDER/SELLER — ai cũng có thể gọi thẳng API.
     */
    private static final Set<String> SELF_REGISTER_ROLES = Set.of("BIDDER", "SELLER");

    private final UserDAO userDAO;
    private final SessionManager sessions;

    /**
     * Khởi tạo handler cho nhóm endpoint xác thực.
     *
     * @param userDAO  DAO user — dùng để validate đăng nhập, kiểm tra trùng
     *                 username/email, và insert user mới khi đăng ký
     * @param sessions service quản lý token — cấp token sau {@code /login} và
     *                 revoke khi {@code /logout}
     */
    public AuthApi(UserDAO userDAO, SessionManager sessions) {
        this.userDAO = userDAO;
        this.sessions = sessions;
    }

    /**
     * Gắn 3 route xác thực vào {@link RestServer}.
     * <p>
     * Lưu ý {@code register} method bị trùng tên với hành động "đăng ký user".
     * Để tránh đệ quy, method handler thực sự được đặt là
     * {@link #registerUser} — phương thức này CHỈ gắn route, không xử lý logic.
     * </p>
     *
     * @param rest {@link RestServer} dùng chung
     */
    public void register(RestServer rest) {
        rest.post("/auth/login",    this::login); // this ở đây trỏ vào instance AuthApi được new ở ServerMain
        rest.post("/auth/register", this::registerUser);
        rest.post("/auth/logout",   this::logout);
    }

    /**
     * Handler cho {@code POST /auth/login}.
     * <p>
     * Validate body có đủ {@code username} + {@code password} → 400 nếu thiếu.
     * Gọi {@link UserDAO#validateLogin} (so sánh password) → 401 nếu sai. Nếu
     * đúng, cấp token mới qua {@link SessionManager#issueToken} và trả
     * {@link Dto.LoginResponse} chứa cả token và thông tin user.
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi đọc/ghi response
     */
    private void login(RestServer.Ctx ctx) throws IOException {
        Dto.LoginRequest req = ctx.bodyAs(Dto.LoginRequest.class);
        if (req == null || req.username() == null || req.password() == null) {
            ctx.badRequest("Thiếu username hoặc password");
            return;
        }
        var found = userDAO.validateLogin(req.username(), req.password());
        if (found.isEmpty()) {
            ctx.unauthorized("Sai tên đăng nhập hoặc mật khẩu");
            return;
        }
        User u = found.get();
        if (u.isSuspended()) {
            ctx.forbidden("Tài khoản đã bị đình chỉ. Vui lòng liên hệ Admin.");
            return;
        }
        String token = sessions.issueToken(u.getId());
        ctx.json(200, new Dto.LoginResponse(token, Dto.UserDto.of(u)));
    }

    /**
     * Handler cho {@code POST /auth/register}.
     * <p>
     * Đặt tên là {@code registerUser} để khỏi trùng với {@link #register(RestServer)}.
     * Quy trình:
     * </p>
     * <ol>
     *   <li>Validate body: phải đủ {@code username}, {@code email}, {@code password} → 400.</li>
     *   <li>Validate {@code role}: chỉ BIDDER hoặc SELLER (mặc định BIDDER nếu không
     *       truyền) → 400 với mọi giá trị khác, kể cả ADMIN.</li>
     *   <li>Check trùng username → 409 code {@code USERNAME_TAKEN}.</li>
     *   <li>Check trùng email → 409 code {@code EMAIL_TAKEN}.</li>
     *   <li>Dựng đối tượng {@link Seller} hoặc {@link Bidder} tuỳ {@code role}.</li>
     *   <li>Insert qua {@link UserDAO#insert} → 500 nếu DB lỗi.</li>
     *   <li>Trả 201 với DTO của user vừa tạo (không kèm password).</li>
     * </ol>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi đọc/ghi response
     */
    private void registerUser(RestServer.Ctx ctx) throws IOException {
        Dto.RegisterRequest req = ctx.bodyAs(Dto.RegisterRequest.class);
        if (req == null || req.username() == null || req.email() == null || req.password() == null) {
            ctx.badRequest("Thiếu trường bắt buộc");
            return;
        }
        String role = (req.role() == null || req.role().isBlank())
                ? "BIDDER" : req.role().trim().toUpperCase();
        if (!SELF_REGISTER_ROLES.contains(role)) {
            ctx.badRequest("Role không hợp lệ — chỉ được đăng ký BIDDER hoặc SELLER");
            return;
        }
        if (userDAO.usernameExists(req.username())) {
            ctx.error(409, "USERNAME_TAKEN", "Tên đăng nhập đã tồn tại");
            return;
        }
        if (userDAO.emailExists(req.email())) {
            ctx.error(409, "EMAIL_TAKEN", "Email đã được sử dụng");
            return;
        }

        String uid = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        User entity = switch (role) {
            case "SELLER" -> new Seller(uid, now, req.username(), req.email(), req.password(),
                    role, new ArrayList<>(), 0.0);
            default        -> new Bidder(uid, now, req.username(), req.email(), req.password(), role);
        };

        boolean ok = userDAO.insert(entity, req.password());
        if (!ok) {
            ctx.serverError("Không tạo được tài khoản");
            return;
        }
        ctx.json(201, Dto.UserDto.of(entity));
    }

    /**
     * Handler cho {@code POST /auth/logout} — revoke token hiện tại.
     * <p>
     * Không check token có hợp lệ hay không — nếu token sai hoặc không có,
     * vẫn trả 200 (idempotent). Logic: client gọi xong endpoint này có thể
     * xoá token cục bộ một cách an toàn.
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi ghi response
     */
    private void logout(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        if (token != null) sessions.revoke(token);
        ctx.json(200, Dto.SuccessResponse.ok());
    }
}
