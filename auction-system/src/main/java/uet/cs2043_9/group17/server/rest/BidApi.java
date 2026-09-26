package uet.cs2043_9.group17.server.rest;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.AutoBidConfig;
import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.dao.AuctionDAO;
import uet.cs2043_9.group17.server.dao.BidDAO;
import uet.cs2043_9.group17.server.dao.UserDAO;
import uet.cs2043_9.group17.server.service.AuctionRegistry;
import uet.cs2043_9.group17.server.service.AutoBidManager;
import uet.cs2043_9.group17.server.service.SessionManager;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;

/**
 * Endpoint đặt giá: {@code POST /auctions/{id}/bids}.
 * <p>
 * Body: {@link Dto.PlaceBidRequest}. Server xác thực token, validate qua
 * {@link Auction#placeBid}, persist xuống DB, đồng thời Observer (đã gắn
 * bởi {@link AuctionRegistry}) sẽ broadcast {@code BID_UPDATE} qua socket.
 * </p>
 */
public class BidApi {

    private final AuctionRegistry registry;
    private final AuctionDAO auctionDAO;
    private final BidDAO bidDAO;
    private final UserDAO userDAO;
    private final SessionManager sessions;
    private final AutoBidManager autoBidManager;

    /**
     * Khởi tạo handler cho nhóm endpoint đặt giá / auto-bid.
     * <p>
     * Phụ thuộc nhiều DAO/service do cần phối hợp 3 thao tác trong cùng một
     * request: (1) chạy logic đặt giá ở entity qua {@link AuctionRegistry},
     * (2) persist xuống DB qua {@link BidDAO}/{@link AuctionDAO}, (3) cập nhật
     * Auto-bid cache qua {@link AutoBidManager}.
     * </p>
     *
     * @param registry       cache Auction để giữ identity (xem {@link AuctionRegistry})
     * @param auctionDAO     DAO phiên — cập nhật giá hiện tại, người dẫn đầu, endTime
     * @param bidDAO         DAO lịch sử bid — insert lượt mới, mark outbid
     * @param userDAO        DAO user — load Bidder từ token
     * @param sessions       xác thực token
     * @param autoBidManager service Auto-bid — save/cancel/load cấu hình
     */
    public BidApi(AuctionRegistry registry, AuctionDAO auctionDAO, BidDAO bidDAO,
                  UserDAO userDAO, SessionManager sessions, AutoBidManager autoBidManager) {
        this.registry = registry;
        this.auctionDAO = auctionDAO;
        this.bidDAO = bidDAO;
        this.userDAO = userDAO;
        this.sessions = sessions;
        this.autoBidManager = autoBidManager;
    }

    /**
     * Gắn 3 route đặt giá / auto-bid vào {@link RestServer}.
     * <ul>
     *   <li>{@code POST   /auctions/{id}/bids}    → {@link #placeBid}  — đặt 1 lượt thủ công</li>
     *   <li>{@code POST   /auctions/{id}/autobid} → {@link #saveAutoBid} — lưu cấu hình tự bid</li>
     *   <li>{@code DELETE /auctions/{id}/autobid} → {@link #cancelAutoBid} — huỷ cấu hình</li>
     * </ul>
     *
     * @param rest {@link RestServer} dùng chung
     */
    public void register(RestServer rest) {
        rest.post("/auctions/{id}/bids", (RestServer.Ctx ctx) -> {
            this.placeBid(ctx);
        }); //Endpoint thao tác đặt giá thủ công, tương đương với rest.post("/auctions/{id}/bids", this::placeBid)
        rest.post("/auctions/{id}/autobid", (RestServer.Ctx ctx) -> {
            this.saveAutoBid(ctx);
        });
        rest.delete("/auctions/{id}/autobid", (RestServer.Ctx ctx) -> {
            this.cancelAutoBid(ctx);
        });
    }

    /**
     * Handler cho {@code POST /auctions/{id}/autobid} — lưu cấu hình Auto-bid.
     * <p>
     * Quy trình xử lý:
     * </p>
     * <ol>
     *   <li>Xác thực token qua {@link SessionManager} → 401 nếu sai.</li>
     *   <li>Kiểm tra caller phải là {@link Bidder} → 403 nếu không.</li>
     *   <li>Validate body: {@code maxBid} và {@code increment} đều phải là số hữu hạn
     *       &gt; 0 → 400 nếu sai.</li>
     *   <li>Kiểm tra phiên tồn tại trong {@link AuctionRegistry} → 404 nếu không có.</li>
     *   <li>Dựng {@link AutoBidConfig} mới và lưu qua {@link AutoBidManager#saveConfig}
     *       (UPSERT: ghi đè nếu Bidder này đã có config cho phiên đó) — engine tính
     *       lại ngay, không chờ tới lượt bid kế tiếp.</li>
     *   <li>Trả 200 với DTO của cấu hình vừa lưu.</li>
     * </ol>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi đọc/ghi response
     */
    private void saveAutoBid(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        var caller = sessions.verifyToken(token);
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return;
        }
        var u = userDAO.findById(caller.get());
        if (u.isEmpty() || !(u.get() instanceof Bidder bidder)) {
            ctx.forbidden("Chỉ Bidder mới được dùng Auto-bid");
            return;
        }
        Dto.AutoBidRequest req = ctx.bodyAs(Dto.AutoBidRequest.class);
        if (req == null || !Double.isFinite(req.maxBid()) || !Double.isFinite(req.increment())
                || req.maxBid() <= 0 || req.increment() <= 0) {
            ctx.badRequest("Thiếu hoặc sai maxBid/increment");
            return;
        }
        String auctionId = ctx.pathParam("id");
        var auction = registry.get(auctionId);
        if (auction.isEmpty()) {
            ctx.notFound("Không tìm thấy phiên " + auctionId);
            return;
        }
        AutoBidConfig cfg = new AutoBidConfig(bidder, req.maxBid(), req.increment());
        boolean ok = autoBidManager.saveConfig(auction.get(), cfg);
        if (!ok) {
            ctx.serverError("Không lưu được cấu hình Auto-bid");
            return;
        }
        ctx.json(200, Dto.AutoBidConfigDto.of(auctionId, cfg));
    }

    /**
     * Handler cho {@code DELETE /auctions/{id}/autobid} — huỷ cấu hình Auto-bid
     * của caller cho một phiên.
     * <p>
     * Chỉ cần token hợp lệ — không cần check role vì việc xoá luôn được giới
     * hạn theo {@code bidderId} = caller (không thể xoá config của người khác).
     * Trả 200 nếu xoá được, 404 nếu không có config nào để xoá.
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi đọc/ghi response
     */
    private void cancelAutoBid(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        var caller = sessions.verifyToken(token);
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return;
        }
        String auctionId = ctx.pathParam("id");
        boolean ok = autoBidManager.cancelConfig(auctionId, caller.get());
        ctx.json(ok ? 200 : 404,
                ok ? Dto.SuccessResponse.ok("Đã hủy Auto-bid")
                   : new Dto.ErrorResponse("NOT_FOUND", "Chưa có cấu hình Auto-bid để hủy"));
    }

    /**
     * Handler cho {@code POST /auctions/{id}/bids} — đặt một lượt giá thủ công.
     * <p>
     * Đây là endpoint <b>quan trọng nhất</b> của hệ thống — phối hợp 3 tầng
     * (entity + DB + Observer/socket) trong cùng một request. Quy trình:
     * </p>
     * <ol>
     *   <li><b>Auth:</b> verify token → 401 nếu sai.</li>
     *   <li><b>Validate body:</b> {@code amount} là số hữu hạn &gt; 0 → 400 nếu sai.</li>
     *   <li><b>Lookup auction:</b> qua {@link AuctionRegistry#get} (cache + load
     *       on-demand) → 404 nếu không có.</li>
     *   <li><b>Lookup bidder:</b> caller phải là {@link Bidder} → 403 nếu là Seller/Admin.</li>
     *   <li><b>Đặt giá ở entity:</b> {@link Auction#tryPlaceBid(Bidder, double, boolean)} —
     *       rỗng nếu phiên đã đóng / giá quá thấp / hết giờ → 422.
     *       Nếu thành công, Observer (gắn bởi Registry) sẽ <i>tự động</i>
     *       broadcast {@code BID_UPDATE} qua socket.</li>
     *   <li><b>Persist:</b> insert bid mới, mark các bid cũ là outbid, cập nhật
     *       giá và người dẫn đầu, đồng bộ {@code endTime} (anti-sniping có thể
     *       đã đẩy giờ kết thúc).</li>
     *   <li>Trả 201 kèm DTO của bid vừa tạo.</li>
     * </ol>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi đọc/ghi response
     */
    private void placeBid(RestServer.Ctx ctx) throws IOException {
        //  Auth
        String token = ctx.header("X-Auth-Token"); //Lấy token từ header
        var caller = sessions.verifyToken(token);//Kiểm tra token có hợp lệ hay không ?
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return;
        }

        // Validate request - Đọc body JSON
        Dto.PlaceBidRequest req = ctx.bodyAs(Dto.PlaceBidRequest.class);
        if (req == null || !Double.isFinite(req.amount()) || req.amount() <= 0) {
            ctx.badRequest("Thiếu hoặc sai amount");
            return;
        }

        //  Tìm phiên theo auctionId
        String auctionId = ctx.pathParam("id");
        var foundAuction = registry.get(auctionId);
        if (foundAuction.isEmpty()) {
            ctx.notFound("Không tìm thấy phiên " + auctionId);
            return;
        }
        Auction auction = foundAuction.get();

        //  Tìm bidder từ token (lấy bidder từ DB)
        var bidderUser = userDAO.findById(caller.get());
        if (bidderUser.isEmpty() || !(bidderUser.get() instanceof Bidder bidder)) {
            ctx.forbidden("Chỉ Bidder mới được đặt giá");
            return;
        }
        if (bidder.isSuspended()) {
            ctx.forbidden("Tài khoản đã bị đình chỉ, không thể đặt giá");
            return;
        }

        //  Gọi placeBid từ entity (Phần Đăng với Hoàng code) (Observer sẽ tự broadcast qua socket)
        var placed = auction.tryPlaceBid(bidder, req.amount(), false);
        if (placed.isEmpty()) {
            ctx.error(422, "INVALID_BID", "Bid không hợp lệ (phiên đóng, giá thấp, hoặc hết giờ)");
            return;
        }

        //  Persist - Lưu bid xuống DataBase (DB)
        // Dùng đúng bid vừa tạo: KHÔNG đọc phần tử cuối của auction.getBids() — lúc này lock
        // của phiên đã nhả, bid khác (hoặc auto-bid engine) có thể đã chen vào sau.
        BidTransaction newest = placed.get();
        bidDAO.insert(auctionId, newest); //Lưu xuống DB qua DAO
        bidDAO.markOutbid(auctionId, newest.getAmount());
        auctionDAO.updatePriceAndLeader(auctionId, newest.getAmount(), bidder.getId(),
                auction.getStatus()); // Cập nhật giá và người dẫn đầu
        // Anti-sniping có thể đã đẩy endTime — đồng bộ
        auctionDAO.updateEndTime(auctionId, auction.getEndTime());

        ctx.json(201, Dto.BidDto.of(newest));  //Nếu thành công, server trả response
    }
}
