package uet.cs2043_9.group17.server.rest;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.dao.AuctionDAO;
import uet.cs2043_9.group17.server.dao.ItemDAO;
import uet.cs2043_9.group17.server.dao.UserDAO;
import uet.cs2043_9.group17.server.service.AuctionRegistry;
import uet.cs2043_9.group17.server.service.SessionManager;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Endpoint cho phiên đấu giá.
 * <ul>
 *   <li>{@code GET    /auctions}           — danh sách tóm tắt</li>
 *   <li>{@code GET    /auctions/{id}}      — chi tiết (kèm bids)</li>
 *   <li>{@code POST   /auctions}           — Seller tạo phiên mới</li>
 *   <li>{@code POST   /auctions/{id}/close} — Seller hoặc Admin đóng phiên thủ công</li>
 * </ul>
 */
public class AuctionApi {

    /** DAO truy vấn/ghi bảng auctions. */
    private final AuctionDAO auctionDAO;
    /** DAO vật phẩm — dùng để kiểm tra item tồn tại + thuộc đúng seller khi tạo phiên. */
    private final ItemDAO itemDAO;
    /** DAO user — dùng để xác định caller có phải Seller hay Admin. */
    private final UserDAO userDAO;
    /** Cache in-memory đảm bảo cùng một {@link Auction} object được dùng giữa các request, để Observer (broadcaster) bám đúng đối tượng. */
    private final AuctionRegistry registry;
    /** Service xác thực token cho mọi endpoint cần đăng nhập. */
    private final SessionManager sessions;

    /**
     * Khởi tạo handler cho nhóm endpoint phiên đấu giá.
     * <p>
     * Cần phụ thuộc cả {@link AuctionDAO} (để load/insert ở DB) lẫn
     * {@link AuctionRegistry} (cache in-memory để giữ identity giữa các request,
     * đảm bảo Observer broadcast đúng đối tượng). {@link ItemDAO}/{@link UserDAO}
     * dùng để validate quan hệ item ↔ seller khi tạo phiên mới.
     * </p>
     *
     * @param auctionDAO DAO phiên đấu giá
     * @param itemDAO    DAO vật phẩm — dùng để check item tồn tại
     * @param userDAO    DAO user — dùng để xác định caller có phải Seller
     * @param registry   cache + gắn Observer cho Auction
     * @param sessions   xác thực token cho mọi endpoint cần đăng nhập
     */
    public AuctionApi(AuctionDAO auctionDAO, ItemDAO itemDAO, UserDAO userDAO,
                      AuctionRegistry registry, SessionManager sessions) {
        this.auctionDAO = auctionDAO;
        this.itemDAO = itemDAO;
        this.userDAO = userDAO;
        this.registry = registry;
        this.sessions = sessions;
    }

    /**
     * Gắn 4 route phiên đấu giá vào {@link RestServer}.
     * <ul>
     *   <li>{@code GET    /auctions}            → {@link #list}</li>
     *   <li>{@code GET    /auctions/{id}}       → {@link #detail}</li>
     *   <li>{@code POST   /auctions}            → {@link #create}</li>
     *   <li>{@code POST   /auctions/{id}/close} → {@link #close}</li>
     * </ul>
     *
     * @param rest {@link RestServer} dùng chung
     */
    public void register(RestServer rest) {
        rest.get ("/auctions",                 this::list);
        rest.get ("/auctions/{id}",            this::detail);
        rest.post("/auctions",                 this::create);
        rest.post("/auctions/{id}/close",      this::close);
        rest.post("/auctions/{id}/cancel",     this::cancel);
    }

    /**
     * Handler cho {@code GET /auctions} — trả về danh sách tóm tắt mọi phiên.
     * <p>
     * Endpoint công khai (không cần token). Mỗi phần tử là
     * {@link Dto.AuctionSummaryDto} — chỉ chứa các field cần cho list view
     * (item name, giá hiện tại, status, endTime) để giảm payload.
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi ghi response
     */
    private void list(RestServer.Ctx ctx) throws IOException {
        List<Auction> all = auctionDAO.findAll();
        List<Dto.AuctionSummaryDto> dtos = all.stream()
                .map(Dto.AuctionSummaryDto::of)
                .collect(Collectors.toList());
        ctx.json(200, dtos);
    }

    /**
     * Handler cho {@code GET /auctions/{id}} — trả về chi tiết một phiên.
     * <p>
     * Dùng {@link AuctionRegistry#get} để load qua cache (giữ identity cho
     * Observer), thay vì gọi {@code auctionDAO.findById} trực tiếp. Trả 404
     * nếu phiên không tồn tại trong cả cache và DB.
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi ghi response
     */
    private void detail(RestServer.Ctx ctx) throws IOException {
        String id = ctx.pathParam("id");
        var found = registry.get(id);
        if (found.isEmpty()) {
            ctx.notFound("Không tìm thấy phiên " + id);
            return;
        }
        ctx.json(200, Dto.AuctionDetailDto.of(found.get()));
    }

    /**
     * Handler cho {@code POST /auctions} — Seller tạo phiên đấu giá mới.
     * <p>
     * Quy trình:
     * </p>
     * <ol>
     *   <li>Auth: verify token → 401.</li>
     *   <li>Caller phải là {@link Seller} (không cho Bidder/Admin tạo phiên) → 403.</li>
     *   <li>Validate body: {@code itemId}, {@code startTime}, {@code endTime}
     *       đều phải có → 400.</li>
     *   <li>Item phải tồn tại trong DB → 400 nếu không.</li>
     *   <li>Sinh {@code auctionId} dạng {@code AUC-XXXXXX} từ UUID rút gọn.</li>
     *   <li>Insert vào DB rồi đăng ký vào {@link AuctionRegistry} (để Observer
     *       của Socket bắt đầu broadcast).</li>
     *   <li>Trả 201 với DTO chi tiết.</li>
     * </ol>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi đọc/ghi response
     */
    private void create(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        var caller = sessions.verifyToken(token);
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return;
        }
        var callerUser = userDAO.findById(caller.get());
        if (callerUser.isEmpty() || !(callerUser.get() instanceof Seller seller)) {
            ctx.forbidden("Chỉ Seller được tạo phiên");
            return;
        }

        Dto.CreateAuctionRequest req = ctx.bodyAs(Dto.CreateAuctionRequest.class);
        if (req == null || req.itemId() == null || req.startTime() == null || req.endTime() == null) {
            ctx.badRequest("Thiếu itemId/startTime/endTime");
            return;
        }
        var item = itemDAO.findById(req.itemId());
        if (item.isEmpty()) {
            ctx.badRequest("Item không tồn tại");
            return;
        }

        String auctionId = "AUC-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Auction a = new Auction(auctionId, req.startPrice(), req.reservePrice(),
                req.startTime(), req.endTime());
        a.setItem(item.get());
        a.setSeller(seller);

        boolean ok = auctionDAO.insert(a);
        if (!ok) {
            ctx.serverError("Không lưu được phiên vào DB");
            return;
        }
        registry.register(a);
        ctx.json(201, Dto.AuctionDetailDto.of(a));
    }

    /**
     * Handler cho {@code POST /auctions/{id}/close} — đóng sớm một phiên.
     * <p>
     * Quy trình:
     * </p>
     * <ol>
     *   <li>Auth: verify token → 401.</li>
     *   <li>Tìm phiên trong {@link AuctionRegistry} → 404 nếu không có.</li>
     *   <li>Quyền: phải là Admin <i>hoặc</i> Seller chủ của phiên → 403 nếu không.</li>
     *   <li>Gọi {@link Auction#close()} (tự đổi sang {@code FINISHED}/{@code CANCELED}
     *       tuỳ có winner hay không) → Observer broadcast {@code AUCTION_CLOSED}.</li>
     *   <li>Persist trạng thái mới vào DB.</li>
     *   <li>Trả 200 với DTO cập nhật.</li>
     * </ol>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi ghi response
     */
    private void close(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        var caller = sessions.verifyToken(token);
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return;
        }

        String id = ctx.pathParam("id");
        var found = registry.get(id);
        if (found.isEmpty()) {
            ctx.notFound("Không tìm thấy phiên " + id);
            return;
        }

        Auction a = found.get();
        User callerUser = userDAO.findById(caller.get()).orElse(null);
        boolean isAdmin = callerUser != null && "ADMIN".equalsIgnoreCase(callerUser.getRole());
        boolean isOwner = a.getSeller() != null && a.getSeller().getId().equals(caller.get());
        if (!isAdmin && !isOwner) {
            ctx.forbidden("Chỉ Seller chủ phiên hoặc Admin được đóng phiên");
            return;
        }

        a.close();
        auctionDAO.updateStatus(id, a.getStatus());
        ctx.json(200, Dto.AuctionDetailDto.of(a));
    }

    /**
     * Handler cho {@code POST /auctions/{id}/cancel} — Admin huỷ cưỡng bức một phiên.
     * <p>
     * Khác với {@link #close} (có thể chốt winner nếu giá đạt reserve),
     * endpoint này gọi {@link Auction#forceCancel()} để <b>luôn</b> ép trạng thái
     * sang {@code CANCELED}. Dành cho tình huống Admin phát hiện vi phạm/gian lận
     * và cần huỷ phiên ngay cả khi đã có người dẫn đầu hợp lệ.
     * </p>
     * <p>
     * Quy trình:
     * </p>
     * <ol>
     *   <li>Auth: verify token → 401.</li>
     *   <li>Caller phải có role {@code ADMIN} → 403.</li>
     *   <li>Tìm phiên trong {@link AuctionRegistry} → 404 nếu không có.</li>
     *   <li>Gọi {@link Auction#forceCancel()} → 409 nếu phiên đã PAID/CANCELED.</li>
     *   <li>Persist trạng thái mới vào DB.</li>
     *   <li>Trả 200 với DTO cập nhật.</li>
     * </ol>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi ghi response
     */
    private void cancel(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        var caller = sessions.verifyToken(token);
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return;
        }

        User callerUser = userDAO.findById(caller.get()).orElse(null);
        if (callerUser == null || !"ADMIN".equalsIgnoreCase(callerUser.getRole())) {
            ctx.forbidden("Chỉ Admin được huỷ cưỡng bức phiên đấu giá");
            return;
        }

        String id = ctx.pathParam("id");
        var found = registry.get(id);
        if (found.isEmpty()) {
            ctx.notFound("Không tìm thấy phiên " + id);
            return;
        }

        Auction a = found.get();
        boolean changed = a.forceCancel();
        if (!changed) {
            ctx.json(409, new Dto.ErrorResponse("CONFLICT",
                    "Phiên đã ở trạng thái " + a.getStatus() + ", không thể huỷ"));
            return;
        }
        auctionDAO.updateStatus(id, a.getStatus());
        ctx.json(200, Dto.AuctionDetailDto.of(a));
    }
}
