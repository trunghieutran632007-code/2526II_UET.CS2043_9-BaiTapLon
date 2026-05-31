package uet.cs2043_9.group17.server.rest;

import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.dao.UserDAO;
import uet.cs2043_9.group17.server.service.SessionManager;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Endpoint quản trị (chỉ ADMIN).
 * <ul>
 *   <li>{@code GET  /admin/users}           — danh sách user</li>
 *   <li>{@code POST /admin/users/{id}/role} — đổi role của user</li>
 * </ul>
 */
public class AdminApi {

    /** DAO truy vấn/cập nhật bảng users (đổi role, đình chỉ, list, …). */
    private final UserDAO userDAO;
    /** Service xác thực token Bearer — dùng để kiểm tra caller có quyền ADMIN trước mỗi action. */
    private final SessionManager sessions;

    /**
     * Khởi tạo handler cho nhóm endpoint quản trị.
     * <p>
     * Đây là controller-style class: chỉ inject phụ thuộc qua constructor, không
     * giữ trạng thái riêng. Vì server xử lý request theo thread-pool, mọi field
     * phụ thuộc phải là thread-safe (cả {@link UserDAO} impl và
     * {@link SessionManager} đều thoả mãn — xem chi tiết trong từng class).
     * </p>
     *
     * @param userDAO  DAO để truy vấn/cập nhật user
     * @param sessions service quản lý token, dùng cho {@link #requireAdmin}
     */
    public AdminApi(UserDAO userDAO, SessionManager sessions) {
        this.userDAO = userDAO;
        this.sessions = sessions;
    }

    /**
     * Gắn các route admin vào {@link RestServer} chung của ứng dụng.
     * <p>
     * Pattern "tự đăng ký": mỗi API group đều có một method {@code register}
     * nhận server làm tham số. {@code ServerMain} chỉ cần {@code new ... .register(rest)}
     * cho từng group rồi gọi {@code rest.start()} — tách định nghĩa route khỏi
     * code khởi động.
     * </p>
     *
     * @param rest {@link RestServer} dùng chung, đã được tạo trước đó
     */
    public void register(RestServer rest) {
        rest.get ("/admin/users",               this::list);
        rest.post("/admin/users/{id}/role",     this::updateRole);
        rest.post("/admin/users/{id}/suspend",  this::updateSuspended);
    }

    /**
     * Helper kiểm tra caller có phải Admin hay không, ghi response lỗi luôn nếu sai.
     * <p>
     * Mẫu sử dụng ở mọi handler trong class này:
     * </p>
     * <pre>{@code
     *   if (!requireAdmin(ctx)) return;
     *   // ... tiếp tục xử lý nếu là Admin
     * }</pre>
     * <p>
     * Trả {@code false} kèm response 401/403 đã được ghi sẵn nếu:
     * </p>
     * <ul>
     *   <li>Thiếu/sai token → 401 với code {@code UNAUTHORIZED}.</li>
     *   <li>Token đúng nhưng user không phải role ADMIN → 403 với code {@code FORBIDDEN}.</li>
     * </ul>
     *
     * @param ctx context của request
     * @return {@code true} nếu caller là Admin và caller được phép tiếp tục
     * @throws IOException nếu lỗi ghi response
     */
    private boolean requireAdmin(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        var caller = sessions.verifyToken(token);
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return false;
        }
        var u = userDAO.findById(caller.get());
        if (u.isEmpty() || !"ADMIN".equalsIgnoreCase(u.get().getRole())) {
            ctx.forbidden("Chỉ ADMIN được dùng endpoint này");
            return false;
        }
        return true;
    }

    /**
     * Handler cho {@code GET /admin/users} — trả về danh sách tất cả user trong hệ thống.
     * <p>
     * Mỗi user được map qua {@link Dto.UserDto#of(User)} để loại bỏ trường
     * password trước khi serialize ra JSON. Trả 200 với mảng (có thể rỗng).
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi ghi response
     */
    private void list(RestServer.Ctx ctx) throws IOException {
        if (!requireAdmin(ctx)) return;
        List<User> all = userDAO.findAll();
        List<Dto.UserDto> dtos = all.stream().map(Dto.UserDto::of).collect(Collectors.toList());
        ctx.json(200, dtos);
    }

    /**
     * Handler cho {@code POST /admin/users/{id}/role} — đổi vai trò của một user.
     * <p>
     * Body request: {@link Dto.UpdateRoleRequest} với trường {@code newRole}.
     * Giá trị {@code newRole} được {@code toUpperCase} trước khi ghi DB để
     * đảm bảo nhất quán schema. Trả 200 nếu update OK, 404 nếu user không tồn tại.
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi đọc/ghi response
     */
    private void updateRole(RestServer.Ctx ctx) throws IOException {
        if (!requireAdmin(ctx)) return;
        String uid = ctx.pathParam("id");
        Dto.UpdateRoleRequest req = ctx.bodyAs(Dto.UpdateRoleRequest.class);
        if (req == null || req.newRole() == null) {
            ctx.badRequest("Thiếu newRole");
            return;
        }
        boolean ok = userDAO.updateRole(uid, req.newRole().toUpperCase());
        ctx.json(ok ? 200 : 404,
                ok ? Dto.SuccessResponse.ok() : new Dto.ErrorResponse("NOT_FOUND", "User không tồn tại"));
    }

    /**
     * Handler cho {@code POST /admin/users/{id}/suspend} — đình chỉ hoặc gỡ
     * đình chỉ một tài khoản.
     * <p>
     * Body: {@link Dto.UpdateSuspendedRequest} với cờ {@code suspended}
     * ({@code true} = đình chỉ, {@code false} = gỡ). Trạng thái này được
     * persist vào cột {@code users.suspended} và sẽ:
     * </p>
     * <ul>
     *   <li>Chặn user đăng nhập (xem {@code AuthApi.login}).</li>
     *   <li>Chặn user đặt giá (xem {@code BidApi.placeBid}).</li>
     * </ul>
     * <p>
     * Trả 200 nếu cập nhật OK, 404 nếu user không tồn tại.
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi đọc/ghi response
     */
    private void updateSuspended(RestServer.Ctx ctx) throws IOException {
        if (!requireAdmin(ctx)) return;
        String uid = ctx.pathParam("id");
        Dto.UpdateSuspendedRequest req = ctx.bodyAs(Dto.UpdateSuspendedRequest.class);
        if (req == null) {
            ctx.badRequest("Thiếu cờ suspended");
            return;
        }
        boolean ok = userDAO.setSuspended(uid, req.suspended());
        ctx.json(ok ? 200 : 404,
                ok ? Dto.SuccessResponse.ok() : new Dto.ErrorResponse("NOT_FOUND", "User không tồn tại"));
    }
}
