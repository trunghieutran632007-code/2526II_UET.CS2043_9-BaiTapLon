package uet.cs2043_9.group17.client.net;

import com.google.gson.reflect.TypeToken;
import uet.cs2043_9.group17.server.util.Dto;
import uet.cs2043_9.group17.server.util.Json;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Singleton client gọi REST API của server.
 * <p>
 * Bao bọc {@link HttpClient} + tự gắn header {@code X-Auth-Token} sau khi login.
 * Mọi response 4xx/5xx được parse thành {@link ApiException} để caller bắt.
 * </p>
 * <p>
 * Cấu hình base URL qua system property {@code api.base} hoặc env {@code API_BASE}.
 * Mặc định {@code http://localhost:7070}.
 * </p>
 */
public class ApiClient {

    /** Base URL mặc định khi không có cấu hình từ system property hay biến môi trường. */
    private static final String DEFAULT_BASE = "http://localhost:7070";

    /** Singleton instance — {@code volatile} để hỗ trợ double-checked locking trong {@link #getInstance()}. */
    private static volatile ApiClient instance;

    /**
     * Lấy về instance dùng chung của {@code ApiClient} theo mẫu Singleton.
     * <p>
     * Sử dụng <b>double-checked locking</b> với biến {@code volatile} để đảm bảo
     * thread-safe mà vẫn không bị chi phí đồng bộ ở mỗi lần gọi:
     * lần đầu sẽ vào khối {@code synchronized} và khởi tạo đúng 1 instance;
     * những lần sau chỉ đọc tham chiếu đã có sẵn.
     * </p>
     * <p>
     * Lần gọi đầu tiên trong toàn bộ ứng dụng sẽ:
     * </p>
     * <ol>
     *   <li>Đọc base URL từ {@code -Dapi.base=...} hoặc biến môi trường
     *       {@code API_BASE}, fallback về {@value #DEFAULT_BASE}.</li>
     *   <li>Tạo {@link HttpClient} với timeout kết nối 5 giây.</li>
     * </ol>
     *
     * @return instance duy nhất của {@code ApiClient} dùng chung toàn app
     */
    public static ApiClient getInstance() {
        if (instance == null) {
            synchronized (ApiClient.class) {
                if (instance == null) instance = new ApiClient(resolveBase());
            }
        }
        return instance;
    }

    /**
     * Xác định base URL theo thứ tự ưu tiên: system property {@code -Dapi.base}
     * → biến môi trường {@code API_BASE} → hằng số {@link #DEFAULT_BASE}.
     * <p>
     * 3 cấp này cho phép cấu hình linh hoạt mà không cần đổi code: dev override
     * bằng sysProp, ops set qua env, người dùng cuối thì dùng giá trị mặc định.
     * </p>
     *
     * @return base URL hiệu lực
     */
    private static String resolveBase() {
        String v = System.getProperty("api.base");
        if (v != null && !v.isBlank()) return v;
        v = System.getenv("API_BASE");
        if (v != null && !v.isBlank()) return v;
        return DEFAULT_BASE;
    }

    // ===== Các field instance =====

    /** URL gốc của server REST, vd {@code "http://localhost:7070"}. Không có dấu {@code /} cuối. */
    private final String baseUrl;
    /** {@link HttpClient} dùng chung cho toàn app — share connection pool nội bộ, tiết kiệm tài nguyên. */
    private final HttpClient http;
    /** Token hiện tại sau khi {@link #login} thành công; {@code volatile} vì có thể bị đọc/ghi từ nhiều thread. */
    private volatile String authToken;
    /** DTO của user đang đăng nhập, cached từ response {@code /auth/login} để các màn hình không phải gọi lại. */
    private volatile Dto.UserDto currentUser;

    /**
     * Constructor private — buộc gọi qua {@link #getInstance()} để giữ Singleton.
     *
     * @param baseUrl URL gốc đã được {@link #resolveBase()} chọn
     */
    private ApiClient(String baseUrl) {
        this.baseUrl = baseUrl;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    /**
     * Trả về địa chỉ gốc của server REST mà client đang trỏ tới.
     *
     * @return URL gốc, ví dụ {@code "http://localhost:7070"}
     */
    public String baseUrl() { return baseUrl; }

    /**
     * Trả về token xác thực hiện tại (nhận được sau khi {@link #login} thành công).
     * <p>
     * Token này được tự động gắn vào header {@code X-Auth-Token} của mọi
     * request gửi đi qua {@link #sendRaw} cho đến khi {@link #clearAuth} hoặc
     * {@link #logout} được gọi.
     * </p>
     *
     * @return chuỗi token, hoặc {@code null} nếu chưa đăng nhập
     */
    public String authToken() { return authToken; }

    /**
     * Trả về thông tin người dùng đang đăng nhập (cached từ response của
     * {@link #login}).
     *
     * @return {@link Dto.UserDto} của user hiện tại, hoặc {@code null} nếu chưa đăng nhập
     */
    public Dto.UserDto currentUser() { return currentUser; }

    /**
     * Kiểm tra xem client đã đăng nhập và có token hợp lệ hay chưa.
     *
     * @return {@code true} nếu đã có {@link #authToken}, ngược lại {@code false}
     */
    public boolean isAuthenticated() { return authToken != null; }

    /**
     * Xoá toàn bộ trạng thái đăng nhập cục bộ ở client (token + thông tin user).
     * <p>
     * Phương thức này <b>không</b> gửi request {@code /auth/logout} đến server —
     * dùng khi cần "đăng xuất nhanh" ở phía client (ví dụ server đã trả 401
     * và caller muốn dọn dẹp trạng thái). Nếu muốn báo cho server biết để
     * revoke token, hãy dùng {@link #logout()} thay thế.
     * </p>
     */
    public void clearAuth() {
        this.authToken = null;
        this.currentUser = null;
    }

    // ===== AUTH =====

    /**
     * Gửi yêu cầu đăng nhập tới endpoint {@code POST /auth/login}.
     * <p>
     * Nếu server trả về 2xx, response chứa cả token và thông tin user sẽ được
     * lưu lại trong {@link #authToken} và {@link #currentUser}, đồng thời mọi
     * request sau đó sẽ tự động đính kèm token để định danh.
     * </p>
     * <p>
     * Nếu server trả về 4xx/5xx (ví dụ sai mật khẩu, user không tồn tại,
     * user bị khoá), phương thức sẽ ném {@link ApiException} với
     * mã lỗi tương ứng (ví dụ {@code BAD_CREDENTIALS}, {@code USER_SUSPENDED}).
     * </p>
     *
     * @param username tên đăng nhập của người dùng
     * @param password mật khẩu thô (sẽ được gửi qua HTTPS / so khớp hash phía server)
     * @return {@link Dto.LoginResponse} chứa token + thông tin user
     * @throws ApiException nếu thông tin đăng nhập sai hoặc có lỗi mạng/server
     */
    public Dto.LoginResponse login(String username, String password) throws ApiException {
        Dto.LoginResponse resp = post("/auth/login", new Dto.LoginRequest(username, password),
                Dto.LoginResponse.class);
        if (resp != null) {
            this.authToken = resp.token();
            this.currentUser = resp.user();
        }
        return resp;
    }

    /**
     * Đăng ký tài khoản mới qua endpoint {@code POST /auth/register}.
     * <p>
     * Server sẽ tự kiểm tra trùng {@code username} / {@code email} — nếu trùng,
     * phương thức ném {@link ApiException} với code {@code USERNAME_TAKEN}
     * hoặc {@code EMAIL_TAKEN}. Sau khi đăng ký thành công, client KHÔNG tự
     * động đăng nhập — caller phải gọi {@link #login} sau đó.
     * </p>
     *
     * @param username tên đăng nhập (phải duy nhất)
     * @param email    email (phải duy nhất, dùng để khôi phục/nhận thông báo)
     * @param password mật khẩu thô (server sẽ hash trước khi lưu)
     * @param role     vai trò mong muốn: {@code "BIDDER"} hoặc {@code "SELLER"}
     *                 ({@code "ADMIN"} chỉ được tạo qua console)
     * @return {@link Dto.UserDto} của tài khoản vừa được tạo
     * @throws ApiException nếu trùng username/email, role không hợp lệ, hoặc lỗi mạng
     */
    public Dto.UserDto register(String username, String email, String password, String role) throws ApiException {
        return post("/auth/register", new Dto.RegisterRequest(username, email, password, role),
                Dto.UserDto.class);
    }

    /**
     * Đăng xuất khỏi server và xoá trạng thái đăng nhập cục bộ.
     * <p>
     * Gọi {@code POST /auth/logout} để server revoke token, sau đó luôn luôn
     * gọi {@link #clearAuth} dù request có thành công hay không. Nuốt mọi
     * exception (network/server) — đăng xuất phía client luôn phải xảy ra
     * ngay cả khi không liên lạc được server.
     * </p>
     */
    public void logout() {
        try { post("/auth/logout", null, Dto.SuccessResponse.class); } catch (Exception ignored) { }
        clearAuth();
    }

    // ===== AUCTIONS =====

    /**
     * Lấy danh sách tóm tắt tất cả phiên đấu giá hiện có ({@code GET /auctions}).
     * <p>
     * Mỗi phần tử là {@link Dto.AuctionSummaryDto} chứa các trường rút gọn
     * (id, tên vật phẩm, giá hiện tại, status, thời gian kết thúc...) — đủ để
     * render trên màn hình danh sách. Muốn xem chi tiết một phiên cụ thể,
     * gọi {@link #getAuction(String)} với {@code auctionId} tương ứng.
     * </p>
     *
     * @return danh sách phiên đấu giá (có thể rỗng, không bao giờ {@code null})
     * @throws ApiException nếu có lỗi mạng hoặc server trả lỗi
     */
    public List<Dto.AuctionSummaryDto> listAuctions() throws ApiException {
        return getList("/auctions", new TypeToken<List<Dto.AuctionSummaryDto>>() {}.getType());
    }

    /**
     * Lấy thông tin chi tiết của một phiên đấu giá ({@code GET /auctions/{id}}).
     * <p>
     * Khác với {@link #listAuctions} (chỉ trả tóm tắt), endpoint này trả về
     * đầy đủ thông tin: item, seller, người dẫn đầu, lịch sử bid, cấu hình
     * auto-bid của bidder hiện tại (nếu có), ... — đủ dữ liệu cho màn hình
     * chi tiết.
     * </p>
     *
     * @param auctionId mã phiên đấu giá (UUID); sẽ được URL-encode an toàn
     * @return {@link Dto.AuctionDetailDto} chi tiết phiên
     * @throws ApiException nếu không tìm thấy phiên ({@code NOT_FOUND}) hoặc lỗi khác
     */
    public Dto.AuctionDetailDto getAuction(String auctionId) throws ApiException {
        return get("/auctions/" + urlEnc(auctionId), Dto.AuctionDetailDto.class);
    }

    /**
     * Tạo mới một phiên đấu giá ({@code POST /auctions}).
     * <p>
     * Chỉ user có vai trò {@code SELLER} hoặc {@code ADMIN} mới được gọi. Server
     * sẽ kiểm tra item thuộc sở hữu của seller, startTime &lt; endTime, và giá
     * khởi điểm/đặt giá phải hợp lệ trước khi insert vào DB.
     * </p>
     *
     * @param req request chứa thông tin phiên (item, giá khởi điểm, mốc thời gian, ...)
     * @return {@link Dto.AuctionDetailDto} của phiên vừa được tạo (có {@code auctionId})
     * @throws ApiException nếu dữ liệu sai, không đủ quyền, hoặc lỗi mạng/server
     */
    public Dto.AuctionDetailDto createAuction(Dto.CreateAuctionRequest req) throws ApiException {
        return post("/auctions", req, Dto.AuctionDetailDto.class);
    }

    /**
     * Đóng sớm một phiên đấu giá ({@code POST /auctions/{id}/close}).
     * <p>
     * Chuyển trạng thái phiên sang {@code FINISHED} (nếu có người đặt giá hợp lệ
     * vượt giá reserve) hoặc {@code CANCELED}. Quyền gọi: chính chủ Seller của
     * phiên hoặc Admin. Bình thường phiên tự đóng theo {@code endTime} — endpoint
     * này dùng khi cần kết thúc thủ công.
     * </p>
     *
     * @param auctionId mã phiên cần đóng
     * @return {@link Dto.AuctionDetailDto} cập nhật với status mới và winner (nếu có)
     * @throws ApiException nếu phiên không tồn tại, đã đóng, hoặc không đủ quyền
     */
    public Dto.AuctionDetailDto closeAuction(String auctionId) throws ApiException {
        return post("/auctions/" + urlEnc(auctionId) + "/close", null, Dto.AuctionDetailDto.class);
    }

    /**
     * Huỷ cưỡng bức một phiên đấu giá ({@code POST /auctions/{id}/cancel}).
     * <p>
     * Khác với {@link #closeAuction} (có thể chốt winner nếu giá đã đạt reserve),
     * endpoint này <b>luôn</b> đưa phiên về trạng thái {@code CANCELED}. Chỉ Admin
     * được gọi — Seller chủ phiên không có quyền. Dùng khi cần huỷ phiên do vi
     * phạm/gian lận, kể cả khi đã có người dẫn đầu hợp lệ.
     * </p>
     *
     * @param auctionId mã phiên cần huỷ
     * @return {@link Dto.AuctionDetailDto} cập nhật với status = CANCELED
     * @throws ApiException nếu không phải Admin, phiên không tồn tại,
     *                      hoặc phiên đã PAID/CANCELED (409 CONFLICT)
     */
    public Dto.AuctionDetailDto cancelAuction(String auctionId) throws ApiException {
        return post("/auctions/" + urlEnc(auctionId) + "/cancel", null, Dto.AuctionDetailDto.class);
    }

    // ===== BIDS =====

    /**
     * Đặt một lượt giá thủ công cho phiên đấu giá ({@code POST /auctions/{id}/bids}).
     * <p>
     * Server sẽ thực hiện đầy đủ các kiểm tra trước khi ghi nhận:
     * </p>
     * <ul>
     *   <li>Phiên còn đang diễn ra ({@code RUNNING}) và chưa quá {@code endTime}.</li>
     *   <li>{@code amount} &gt; {@code currentPrice + minIncrement}.</li>
     *   <li>Người đặt giá không phải seller của chính phiên đó.</li>
     *   <li>Người đặt giá không bị Admin khoá (suspended).</li>
     * </ul>
     * <p>
     * Tham số {@code autoBid} chỉ là cờ <i>thông tin</i> để gắn vào bid record
     * (đánh dấu lượt bid này do auto-bid engine sinh ra hay do user nhấn nút).
     * Để bật cơ chế tự bid liên tục, dùng {@link #saveAutoBid} thay vì gọi
     * lặp lại phương thức này.
     * </p>
     *
     * @param auctionId mã phiên đang đặt giá
     * @param amount    số tiền đặt (đơn vị VNĐ)
     * @param autoBid   {@code true} nếu lượt bid do auto-bid engine sinh ra
     * @return {@link Dto.BidDto} chứa thông tin lượt bid vừa ghi nhận
     * @throws ApiException nếu bid không hợp lệ (quá thấp, phiên đã đóng, ...) hoặc lỗi mạng
     */
    public Dto.BidDto placeBid(String auctionId, double amount, boolean autoBid) throws ApiException {
        return post("/auctions/" + urlEnc(auctionId) + "/bids", //tạo url, ví dụ: /auctions/AUC-123/bids
                new Dto.PlaceBidRequest(currentUser != null ? currentUser.id() : null, amount, autoBid),
                Dto.BidDto.class);
    }

    /**
     * Lưu cấu hình đấu giá tự động (auto-bid) cho phiên đang theo dõi
     * ({@code POST /auctions/{id}/autobid}).
     * <p>
     * Sau khi cấu hình được lưu, mỗi khi có ai đó vượt giá người dùng hiện tại,
     * {@code AutoBidManager} phía server sẽ tự đặt một lượt bid mới bằng
     * {@code currentPrice + increment} cho đến khi đạt {@code maxBid}.
     * Gọi lại với cùng {@code auctionId} sẽ ghi đè cấu hình cũ; muốn dừng thì
     * dùng {@link #cancelAutoBid}.
     * </p>
     *
     * @param auctionId mã phiên áp dụng auto-bid
     * @param maxBid    giá tối đa người dùng chấp nhận trả (VNĐ)
     * @param increment bước nhảy mỗi lần auto-bid (VNĐ); phải ≥ bước tối thiểu của phiên
     * @return {@link Dto.AutoBidConfigDto} của cấu hình vừa lưu
     * @throws ApiException nếu phiên đã đóng, {@code maxBid} ≤ giá hiện tại, hoặc lỗi mạng
     */
    public Dto.AutoBidConfigDto saveAutoBid(String auctionId, double maxBid, double increment) throws ApiException {
        return post("/auctions/" + urlEnc(auctionId) + "/autobid",
                new Dto.AutoBidRequest(maxBid, increment),
                Dto.AutoBidConfigDto.class);
    }

    /**
     * Huỷ cấu hình auto-bid của user hiện tại trên một phiên
     * ({@code DELETE /auctions/{id}/autobid}).
     * <p>
     * Khác với các phương thức trên, phương thức này <b>không ném exception</b>
     * — mọi lỗi (kể cả mạng và 4xx/5xx) đều được nuốt và trả về {@code false}.
     * Lý do: caller (thường là controller UI) thường chỉ cần biết "đã huỷ
     * được hay chưa" để cập nhật giao diện, không cần phân biệt nguyên nhân.
     * </p>
     *
     * @param auctionId mã phiên cần huỷ cấu hình auto-bid
     * @return {@code true} nếu server xác nhận huỷ thành công; {@code false} nếu có lỗi
     */
    public boolean cancelAutoBid(String auctionId) {
        try {
            send("DELETE", "/auctions/" + urlEnc(auctionId) + "/autobid", null,
                    Dto.SuccessResponse.class);
            return true;
        } catch (ApiException e) {
            return false;
        }
    }

    // ===== ITEMS =====

    /**
     * Lấy danh sách vật phẩm thuộc sở hữu của Seller đang đăng nhập
     * ({@code GET /items?seller={id}}).
     * <p>
     * Sẽ check trước phía client: nếu chưa đăng nhập, ném {@link ApiException}
     * với code {@code UNAUTHORIZED} thay vì gửi request "rác" lên server.
     * Endpoint cũng được server tự lọc theo {@link #currentUser} — Seller
     * không thể truy vấn item của Seller khác.
     * </p>
     *
     * @return danh sách item của user hiện tại (có thể rỗng)
     * @throws ApiException nếu chưa đăng nhập hoặc lỗi mạng/server
     */
    public List<Dto.ItemDto> listMyItems() throws ApiException {
        if (currentUser == null) throw new ApiException(401, "UNAUTHORIZED", "Chưa đăng nhập");
        return getList("/items?seller=" + urlEnc(currentUser.id()),
                new TypeToken<List<Dto.ItemDto>>() {}.getType());
    }

    /**
     * Tạo mới một vật phẩm cho Seller hiện tại ({@code POST /items}).
     * <p>
     * Server tự gán {@code sellerId} từ token (bỏ qua giá trị trong request body
     * nếu cố tình truyền sellerId khác). Tuỳ theo {@code category}
     * (ART/ELECTRONICS/VEHICLE), server sẽ validate các trường đặc thù
     * (vd: ART phải có {@code artist} + {@code medium}, VEHICLE phải có
     * {@code make} + {@code model} + {@code year}, ...).
     * </p>
     *
     * @param req request chứa thông tin vật phẩm (đủ field cho cả 3 loại)
     * @return {@link Dto.ItemDto} của vật phẩm vừa tạo (có id được server sinh)
     * @throws ApiException nếu thiếu trường bắt buộc, không đủ quyền, hoặc lỗi mạng
     */
    public Dto.ItemDto createItem(Dto.CreateItemRequest req) throws ApiException {
        return post("/items", req, Dto.ItemDto.class);
    }

    /**
     * Cập nhật thông tin vật phẩm hiện có ({@code PUT /items/{id}}).
     * <p>
     * Chỉ chủ sở hữu (Seller) hoặc Admin được sửa. Server từ chối cập nhật
     * nếu vật phẩm đang nằm trong một phiên đấu giá {@code RUNNING} để tránh
     * đổi spec giữa chừng.
     * </p>
     *
     * @param itemId mã vật phẩm cần cập nhật
     * @param req    nội dung mới (toàn bộ các trường — đây là PUT chứ không phải PATCH)
     * @return {@link Dto.ItemDto} sau khi cập nhật
     * @throws ApiException nếu không tìm thấy item, không đủ quyền, item đang đấu giá, hoặc lỗi mạng
     */
    public Dto.ItemDto updateItem(String itemId, Dto.CreateItemRequest req) throws ApiException {
        return send("PUT", "/items/" + urlEnc(itemId), req, Dto.ItemDto.class);
    }

    /**
     * Xoá một vật phẩm khỏi hệ thống ({@code DELETE /items/{id}}).
     * <p>
     * Không ném exception — mọi lỗi đều quy về {@code false} (xem giải thích
     * tương tự ở {@link #cancelAutoBid}). Server từ chối xoá nếu vật phẩm
     * đang được tham chiếu trong phiên đấu giá ({@code RUNNING}/{@code FINISHED}/{@code PAID}).
     * </p>
     *
     * @param itemId mã vật phẩm cần xoá
     * @return {@code true} nếu server xoá thành công; {@code false} nếu bị từ chối hoặc lỗi mạng
     */
    public boolean deleteItem(String itemId) {
        try {
            send("DELETE", "/items/" + urlEnc(itemId), null, Dto.SuccessResponse.class);
            return true;
        } catch (ApiException e) {
            return false;
        }
    }

    // ===== ADMIN =====

    /**
     * Lấy toàn bộ danh sách người dùng trong hệ thống ({@code GET /admin/users}).
     * <p>
     * Endpoint này yêu cầu user gọi phải có vai trò {@code ADMIN}; nếu không,
     * server trả 403 và phương thức ném {@link ApiException} với code
     * {@code FORBIDDEN}. Trả về cả user đang hoạt động và user bị khoá.
     * </p>
     *
     * @return danh sách {@link Dto.UserDto} của mọi user
     * @throws ApiException nếu không phải Admin hoặc lỗi mạng/server
     */
    public List<Dto.UserDto> listUsers() throws ApiException {
        return getList("/admin/users", new TypeToken<List<Dto.UserDto>>() {}.getType());
    }

    /**
     * Cập nhật vai trò của một user ({@code POST /admin/users/{id}/role}).
     * <p>
     * Chỉ Admin được gọi. Dùng cho các tác vụ như nâng SELLER lên ADMIN, hoặc
     * "đình chỉ" user bằng cách đổi role sang một giá trị đặc biệt
     * (tuỳ schema phía server). Không ném exception — caller chỉ cần biết
     * thành công hay không.
     * </p>
     *
     * @param userId  mã user cần đổi vai trò
     * @param newRole vai trò mới ({@code "BIDDER"} / {@code "SELLER"} / {@code "ADMIN"})
     * @return {@code true} nếu cập nhật thành công; {@code false} nếu bị từ chối hoặc lỗi mạng
     */
    public boolean updateRole(String userId, String newRole) {
        try {
            post("/admin/users/" + urlEnc(userId) + "/role",
                    new Dto.UpdateRoleRequest(newRole), Dto.SuccessResponse.class);
            return true;
        } catch (ApiException e) {
            return false;
        }
    }

    /**
     * Đình chỉ hoặc gỡ đình chỉ tài khoản ({@code POST /admin/users/{id}/suspend}).
     * <p>
     * Chỉ Admin được gọi. Khi {@code suspended=true}, server sẽ chặn user này
     * đăng nhập và đặt giá. Không ném exception — caller chỉ cần biết thành
     * công hay không.
     * </p>
     *
     * @param userId    mã user cần đình chỉ / gỡ
     * @param suspended {@code true} để đình chỉ, {@code false} để gỡ
     * @return {@code true} nếu cập nhật thành công; {@code false} nếu bị từ chối hoặc lỗi mạng
     */
    public boolean setUserSuspended(String userId, boolean suspended) {
        try {
            post("/admin/users/" + urlEnc(userId) + "/suspend",
                    new Dto.UpdateSuspendedRequest(suspended), Dto.SuccessResponse.class);
            return true;
        } catch (ApiException e) {
            return false;
        }
    }

    // ===== HTTP helpers =====

    /**
     * Helper rút gọn cho request {@code GET} trả về một đối tượng đơn lẻ.
     * <p>
     * Uỷ thác trực tiếp cho {@link #send} với method {@code "GET"} và body
     * {@code null}. Tự động parse JSON trả về thành kiểu {@code T} qua Gson;
     * nếu server trả 4xx/5xx sẽ ném {@link ApiException} với mã lỗi tương ứng.
     * </p>
     * <p>
     * <b>Thường được gọi ở thao tác:</b> Xem chi tiết phiên đấu giá
     * ({@link #getAuction}) — bất kỳ thao tác đọc đơn lẻ nào cần kết quả là
     * một object (không phải list).
     * </p>
     *
     * @param <T>  kiểu của đối tượng JSON sẽ được parse
     * @param path đường dẫn endpoint (nối sau {@link #baseUrl}), bắt đầu bằng dấu {@code /}
     * @param type {@code Class} của kiểu trả về, dùng cho Gson để parse JSON
     * @return đối tượng đã parse, hoặc {@code null} nếu body rỗng
     * @throws ApiException nếu server trả 4xx/5xx hoặc có lỗi mạng
     */
    private <T> T get(String path, Class<T> type) throws ApiException {
        return send("GET", path, null, type);
    }

    /**
     * Helper rút gọn cho request {@code GET} trả về một <b>danh sách</b> đối tượng.
     * <p>
     * Khác với {@link #get}, helper này nhận {@link java.lang.reflect.Type}
     * (thường lấy qua {@code new TypeToken<List<...>>(){}.getType()}) để xử lý
     * generic erasure — Gson cần biết kiểu phần tử bên trong {@code List<T>} mới
     * parse đúng. Không thể dùng {@link #send} ở đây vì {@code send} yêu cầu
     * {@code Class<T>} (không biểu diễn được {@code List<T>}).
     * </p>
     * <p>
     * <b>Thường được gọi ở thao tác:</b> Liệt kê các phiên đấu giá
     * ({@link #listAuctions}), liệt kê item của Seller ({@link #listMyItems}),
     * và liệt kê user trong trang Admin ({@link #listUsers}).
     * </p>
     *
     * @param <T>  kiểu phần tử của danh sách trả về
     * @param path đường dẫn endpoint
     * @param type {@code Type} mô tả {@code List<T>} (lấy qua {@code TypeToken})
     * @return danh sách đã parse (có thể rỗng, không bao giờ {@code null} nếu server trả mảng JSON)
     * @throws ApiException nếu server trả 4xx/5xx hoặc có lỗi mạng
     */
    private <T> T getList(String path, java.lang.reflect.Type type) throws ApiException {
        HttpResponse<String> resp = sendRaw("GET", path, null);
        if (resp.statusCode() >= 400) throw parseError(resp);
        return Json.gson().fromJson(resp.body(), type);
    }

    /**
     * Helper rút gọn cho request {@code POST} (gửi body JSON và nhận về đối tượng).
     * <p>
     * Uỷ thác cho {@link #send} với method {@code "POST"}. Body có thể là
     * {@code null} (ví dụ với endpoint {@code POST /auth/logout} không cần body)
     * — khi đó request gửi đi sẽ có {@code Content-Length: 0}.
     * </p>
     * <p>
     * <b>Thường được gọi ở thao tác:</b> Đăng nhập ({@link #login}), Đăng ký
     * ({@link #register}), Đăng xuất ({@link #logout}), Tạo phiên đấu giá
     * ({@link #createAuction}), Đóng phiên ({@link #closeAuction}),
     * <b>Đặt giá</b> ({@link #placeBid}), Lưu cấu hình auto-bid
     * ({@link #saveAutoBid}), Tạo item ({@link #createItem}), Đổi role
     * ({@link #updateRole}).
     * </p>
     *
     * @param <T>  kiểu của đối tượng JSON sẽ được parse từ response
     * @param path đường dẫn endpoint
     * @param body đối tượng sẽ được serialize sang JSON làm request body, hoặc {@code null}
     * @param type {@code Class} của kiểu trả về
     * @return đối tượng đã parse từ response, hoặc {@code null} nếu body rỗng
     * @throws ApiException nếu server trả 4xx/5xx hoặc có lỗi mạng
     */
    private <T> T post(String path, Object body, Class<T> type) throws ApiException {
        return send("POST", path, body, type);
    }

    /**
     * Helper lõi cho mọi HTTP method có response là đối tượng đơn lẻ.
     * <p>
     * Quy trình: gọi {@link #sendRaw} để gửi request, nếu status ≥ 400 thì
     * parse body thành {@link ApiException} qua {@link #parseError} và ném ra;
     * ngược lại parse body thành kiểu {@code T} qua Gson. Nếu {@code type}
     * là {@code null} hoặc body rỗng thì trả {@code null} (dùng cho các response
     * "ack-only" như {@code SuccessResponse}).
     * </p>
     * <p>
     * <b>Thường được gọi ở thao tác:</b> Là backbone của {@link #get} và
     * {@link #post}; được gọi trực tiếp với method khác như {@code "PUT"} khi
     * Cập nhật item ({@link #updateItem}) và {@code "DELETE"} khi Xoá item
     * ({@link #deleteItem}) / Huỷ auto-bid ({@link #cancelAutoBid}).
     * </p>
     *
     * @param <T>    kiểu của đối tượng JSON sẽ được parse
     * @param method HTTP method ({@code "GET"}, {@code "POST"}, {@code "PUT"}, {@code "DELETE"}, ...)
     * @param path   đường dẫn endpoint
     * @param body   đối tượng để serialize sang JSON, hoặc {@code null} nếu không có body
     * @param type   {@code Class} của kiểu trả về, hoặc {@code null} nếu không cần parse response
     * @return đối tượng đã parse, hoặc {@code null} nếu {@code type == null} / body rỗng
     * @throws ApiException nếu server trả 4xx/5xx hoặc có lỗi mạng
     */
    private <T> T send(String method, String path, Object body, Class<T> type) throws ApiException {
        HttpResponse<String> resp = sendRaw(method, path, body);
        if (resp.statusCode() >= 400) throw parseError(resp);
        if (type == null || resp.body().isBlank()) return null;
        return Json.parse(resp.body(), type);
    }

    /**
     * Helper cấp thấp nhất — thực sự build {@link HttpRequest} và gửi qua
     * {@link HttpClient}, trả về response thô để các helper trên xử lý.
     * <p>
     * Trách nhiệm chính:
     * </p>
     * <ul>
     *   <li>Ghép {@link #baseUrl} với {@code path} thành URI hoàn chỉnh.</li>
     *   <li>Set timeout 10 giây và header {@code Content-Type: application/json; charset=utf-8}.</li>
     *   <li>Tự gắn header {@code X-Auth-Token} nếu user đã đăng nhập (khác với
     *       các helper khác, đây là nơi DUY NHẤT đọc {@link #authToken}).</li>
     *   <li>Serialize {@code body} sang JSON UTF-8 qua Gson, hoặc gửi không body
     *       nếu {@code body == null}.</li>
     *   <li>Quy mọi {@link IOException} / {@link InterruptedException} về
     *       {@link ApiException} với code {@code "NETWORK"} (status 0).</li>
     * </ul>
     * <p>
     * <b>Thường được gọi ở thao tác:</b> Không gọi trực tiếp từ bên ngoài
     * package — là backbone chung của {@link #send} (cho mọi thao tác đơn lẻ)
     * và {@link #getList} (cho các thao tác liệt kê). Mọi tương tác mạng đều
     * cuối cùng đi qua đây.
     * </p>
     *
     * @param method HTTP method
     * @param path   đường dẫn endpoint
     * @param body   đối tượng để serialize sang JSON, hoặc {@code null}
     * @return response thô (status code + body dạng String UTF-8)
     * @throws ApiException nếu có lỗi mạng (code {@code "NETWORK"})
     */
    private HttpResponse<String> sendRaw(String method, String path, Object body) throws ApiException {
        try {
            //Tạo request bằng HttpRequest
            HttpRequest.Builder b = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json; charset=utf-8");
            //Nếu user đã login, nó gắn thêm token
            if (authToken != null) b.header("X-Auth-Token", authToken);

            String bodyStr = body == null ? "" : Json.stringify(body);//Chuyển đổi từ Object Java ->String dạng JSON (qua Gson)
            HttpRequest.BodyPublisher pub = body == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(bodyStr, StandardCharsets.UTF_8);

            b.method(method, pub);
            return http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));// Dòng thực sự gửi request
        } catch (IOException | InterruptedException e) {
            throw new ApiException(0, "NETWORK", "Lỗi mạng: " + e.getMessage());
        }
    }

    /**
     * Chuyển response lỗi (status ≥ 400) thành {@link ApiException}.
     * <p>
     * Cố gắng parse body theo định dạng chuẩn {@link Dto.ErrorResponse} của
     * server (chứa {@code code} + {@code message}) — nếu parse được, dùng các
     * trường đó để tạo exception "đẹp". Nếu body không phải JSON chuẩn (ví dụ
     * server trả về HTML khi gặp lỗi 500, hoặc proxy chen vào), fallback về
     * code {@code "HTTP_<status>"} và dùng raw body làm message.
     * </p>
     * <p>
     * <b>Thường được gọi ở thao tác:</b> Không gọi trực tiếp — được dùng nội bộ
     * bởi {@link #send} và {@link #getList} ngay khi phát hiện status code ≥ 400,
     * tức là MỌI thao tác lỗi (Sai mật khẩu khi Đăng nhập, Đặt giá thấp hơn
     * mức tối thiểu, Đóng phiên không đủ quyền, ...).
     * </p>
     *
     * @param resp response thô từ {@link #sendRaw} có status ≥ 400
     * @return {@link ApiException} đã được điền sẵn status/code/message
     */
    private ApiException parseError(HttpResponse<String> resp) {
        try {
            Dto.ErrorResponse err = Json.parse(resp.body(), Dto.ErrorResponse.class);
            if (err != null) return new ApiException(resp.statusCode(), err.code(), err.message());
        } catch (Exception ignored) { }
        return new ApiException(resp.statusCode(), "HTTP_" + resp.statusCode(), resp.body());
    }

    /**
     * URL-encode an toàn một đoạn chuỗi để nhét vào path/query string.
     * <p>
     * Dùng {@link URLEncoder#encode(String, java.nio.charset.Charset)} với
     * charset UTF-8 — đảm bảo các ký tự đặc biệt (dấu cách, ký tự tiếng Việt,
     * {@code /}, {@code &}, ...) trong id/tên không phá vỡ URL hoặc bị server
     * hiểu sai. Tham số {@code null} được coi như chuỗi rỗng để tránh
     * {@link NullPointerException}.
     * </p>
     * <p>
     * <b>Thường được gọi ở thao tác:</b> Mọi thao tác có ID động trong path —
     * Xem chi tiết phiên ({@link #getAuction}), Đóng phiên
     * ({@link #closeAuction}), <b>Đặt giá</b> / <b>thoát khỏi phiên</b> qua
     * {@link #placeBid} và {@link #cancelAutoBid}, Cập nhật / Xoá item
     * ({@link #updateItem}, {@link #deleteItem}), Đổi role
     * ({@link #updateRole}).
     * </p>
     *
     * @param s chuỗi cần encode, có thể là {@code null}
     * @return chuỗi đã được URL-encode theo UTF-8 (chuỗi rỗng nếu input {@code null})
     */
    private static String urlEnc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    /**
     * Exception thống nhất cho mọi loại lỗi khi gọi REST API.
     * <p>
     * Bao gồm 3 loại lỗi chính, phân biệt qua {@link #status()} và {@link #code()}:
     * </p>
     * <ul>
     *   <li><b>Lỗi mạng</b> (timeout, không kết nối được server): {@code status = 0},
     *       {@code code = "NETWORK"}.</li>
     *   <li><b>Lỗi nghiệp vụ từ server</b> (validate, không đủ quyền, ...):
     *       {@code status} là HTTP status (400/401/403/404/409/...), {@code code}
     *       là mã lỗi do server đặt ra (vd: {@code "USERNAME_TAKEN"},
     *       {@code "BAD_CREDENTIALS"}, {@code "NOT_FOUND"}, ...).</li>
     *   <li><b>Lỗi không parse được response</b>: {@code status} là HTTP status,
     *       {@code code = "HTTP_" + status}, message là raw body.</li>
     * </ul>
     * <p>
     * Caller nên dùng {@link #code()} để rẽ nhánh xử lý (tin cậy hơn so với
     * khớp message theo chuỗi tiếng Việt/tiếng Anh).
     * </p>
     */
    public static class ApiException extends Exception {
        /** HTTP status code đi kèm — {@code 0} nếu là lỗi mạng (không có response). */
        private final int status;
        /** Mã lỗi nghiệp vụ do server đặt (vd {@code "USERNAME_TAKEN"}) hoặc {@code "NETWORK"}/{@code "HTTP_<n>"} do client đặt. */
        private final String code;

        /**
         * Tạo một {@code ApiException} với mã HTTP status, mã nghiệp vụ và mô tả.
         * <p>
         * Message của exception (truy cập qua {@link #getMessage()}) sẽ được
         * gói theo định dạng {@code "[status/code] message"} để tiện log.
         * </p>
         *
         * @param status  HTTP status code (0 cho lỗi mạng)
         * @param code    mã lỗi nghiệp vụ do server hoặc client đặt
         * @param message mô tả lỗi để hiển thị / log
         */
        public ApiException(int status, String code, String message) {
            super("[" + status + "/" + code + "] " + message);
            this.status = status;
            this.code = code;
        }

        /**
         * Trả về HTTP status code đi kèm exception.
         *
         * @return mã HTTP (vd: 400, 401, 404), hoặc {@code 0} nếu là lỗi mạng
         */
        public int status() { return status; }

        /**
         * Trả về mã lỗi nghiệp vụ (server-defined hoặc client-defined).
         * <p>
         * Đây là kênh chính để caller phân biệt loại lỗi (xem các code chuẩn
         * trong JavaDoc của class).
         * </p>
         *
         * @return mã lỗi (vd: {@code "NETWORK"}, {@code "USERNAME_TAKEN"}, ...)
         */
        public String code() { return code; }
    }
}
