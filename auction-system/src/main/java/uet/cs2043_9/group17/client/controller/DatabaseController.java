package uet.cs2043_9.group17.client.controller;

import uet.cs2043_9.group17.client.net.ApiClient;
import uet.cs2043_9.group17.model.entity.Admin;
import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.util.Dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Tiện ích mapping {@link Dto} ↔ entity và load Auction qua REST.
 * <p>
 * Sau khi tách Client–Server, client KHÔNG còn cần truy cập DB. Class này
 * giữ lại pattern Singleton (Bill Pugh idiom) cho rubric #3, nhưng vai trò
 * đã thu hẹp:
 * </p>
 * <ul>
 *   <li>Các static mapper {@link #toUserEntity}, {@link #toItemEntity},
 *       {@link #toAuctionEntity} giúp controller chuyển DTO JSON sang entity
 *       OOP để dùng trong UI.</li>
 *   <li>Method {@link #loadAuctionEntity(String)} bọc gọi REST + map cho các
 *       màn hình cần Auction đầy đủ (vd Payment).</li>
 * </ul>
 *
 * @author Nhóm 17 - CS2043
 * @version 4.0 — chỉ còn vai trò mapper + thin loader
 */
public class DatabaseController {

    private static final Logger LOGGER = Logger.getLogger(DatabaseController.class.getName());

    /**
     * Constructor riêng tư để chặn khởi tạo trực tiếp từ bên ngoài.
     * Mọi truy cập phải đi qua {@link #getInstance()} để đảm bảo
     * toàn bộ ứng dụng dùng chung một instance duy nhất (Singleton).
     */
    private DatabaseController() { }

    /**
     * Holder tĩnh giữ instance duy nhất theo mẫu Initialization-on-demand Holder.
     * <p>
     * Class này chỉ được JVM nạp khi {@link #getInstance()} được gọi lần đầu,
     * nhờ vậy đảm bảo thread-safe khi khởi tạo mà không cần khoá đồng bộ.
     * </p>
     */
    private static class Holder {
        private static final DatabaseController INSTANCE = new DatabaseController();
    }

    /**
     * Lấy instance singleton (lazy theo mẫu Initialization-on-demand Holder).
     * <p>
     * Class {@code Holder} chỉ được nạp khi method này được gọi lần đầu —
     * thread-safe mà không cần {@code synchronized}, nhờ vào ngữ nghĩa
     * class-loading của JVM.
     * </p>
     *
     * @return instance dùng chung của {@code DatabaseController}
     */
    public static DatabaseController getInstance() {
        return Holder.INSTANCE;
    }

    /**
     * Lấy chi tiết phiên đấu giá qua REST + dựng lại Auction entity tối thiểu
     * (đủ field hiển thị cho UI và Payment). KHÔNG gắn Observer; controller
     * tự subscribe SocketSubscriber để nhận realtime.
     */
    public Auction loadAuctionEntity(String auctionId) {
        try {
            Dto.AuctionDetailDto dto = ApiClient.getInstance().getAuction(auctionId);
            return toAuctionEntity(dto);
        } catch (ApiClient.ApiException e) {
            LOGGER.log(Level.WARNING, "loadAuctionEntity error: " + e.getMessage());
            return null;
        }
    }

    // ===== Static mappers (DTO → entity) =====

    /**
     * Chuyển {@link Dto.AuctionDetailDto} nhận từ server thành entity
     * {@link Auction} dùng cho UI.
     * <p>
     * Các trường vắng mặt được fallback về giá trị an toàn (vd
     * {@code startTime} thiếu → giờ hiện tại trừ 1 tiếng) để UI không phải
     * xử lý {@code null}. Nested DTO (item / seller / currentLeader) được
     * map đệ quy qua {@link #toItemEntity} và {@link #toUserEntity}.
     * </p>
     *
     * @param d DTO nhận từ REST; có thể {@code null}
     * @return entity {@code Auction}, hoặc {@code null} nếu DTO là {@code null}
     */
    public static Auction toAuctionEntity(Dto.AuctionDetailDto d) {
        if (d == null) return null;
        Auction a = new Auction(
                d.auctionId(), d.startPrice(), d.reservePrice(),
                d.startTime() != null ? d.startTime() : LocalDateTime.now().minusHours(1),
                d.endTime()   != null ? d.endTime()   : LocalDateTime.now().plusHours(1)
        );
        if (d.status() != null) a.setStatus(d.status());
        a.setCurrentPrice(d.currentPrice());

        if (d.item() != null) {
            var item = toItemEntity(d.item());
            if (item != null) a.setItem(item);
        }
        if (d.seller() != null) {
            User s = toUserEntity(d.seller());
            if (s instanceof Seller seller) a.setSeller(seller);
        }
        if (d.currentLeader() != null) {
            User l = toUserEntity(d.currentLeader());
            if (l instanceof Bidder b) a.setCurrentLeader(b);
        }
        return a;
    }

    /**
     * Chuyển {@link Dto.ItemDto} thành entity {@code Item} với đúng subclass
     * theo {@code category}.
     * <p>
     * Switch trên {@code category} (ART/ELECTRONICS/VEHICLE) để dựng đúng
     * {@code Art}/{@code Electronics}/{@code Vehicle}. Nếu category không
     * khớp với 3 giá trị trên, trả về {@code null} để caller xử lý.
     * </p>
     *
     * @param d DTO item nhận từ REST; có thể {@code null}
     * @return entity item đúng subclass, hoặc {@code null} nếu DTO {@code null} hoặc category lạ
     */
    public static uet.cs2043_9.group17.model.entity.Item toItemEntity(Dto.ItemDto d) {
        if (d == null) return null;
        LocalDateTime ca = d.createdAt() != null ? d.createdAt() : LocalDateTime.now();
        return switch (d.category() == null ? "" : d.category().toUpperCase()) {
            case "ART" -> new uet.cs2043_9.group17.model.entity.Art(
                    d.id(), ca, d.name(), d.description(), d.imageUrl(), d.condition(),
                    nullSafeStr(d.artist()),
                    nullSafeInt(d.artYear()),
                    nullSafeStr(d.medium()));
            case "ELECTRONICS" -> new uet.cs2043_9.group17.model.entity.Electronics(
                    d.id(), ca, d.name(), d.description(), d.imageUrl(), d.condition(),
                    nullSafeStr(d.brand()),
                    nullSafeStr(d.electronicsModel()),
                    nullSafeInt(d.warrantyMonths()));
            case "VEHICLE" -> new uet.cs2043_9.group17.model.entity.Vehicle(
                    d.id(), ca, d.name(), d.description(), d.imageUrl(), d.condition(),
                    nullSafeStr(d.make()),
                    nullSafeStr(d.vehicleModel()),
                    nullSafeInt(d.vehicleYear()),
                    nullSafeInt(d.mileage()));
            default -> null;
        };
    }

    /**
     * Chuyển {@link Dto.UserDto} thành entity {@code User} với đúng subclass
     * theo {@code role}.
     * <p>
     * Trường password được set thành {@code "***"} (placeholder) — server
     * không bao giờ trả mật khẩu trong DTO, và UI cũng không cần. Nếu role
     * trả về là {@code null}, mặc định coi như BIDDER.
     * </p>
     *
     * @param d DTO user nhận từ REST; có thể {@code null}
     * @return entity {@code Admin}/{@code Seller}/{@code Bidder} tuỳ role, hoặc {@code null}
     */
    public static User toUserEntity(Dto.UserDto d) {
        if (d == null) return null;
        String role = d.role() == null ? "BIDDER" : d.role().toUpperCase();
        LocalDateTime created = d.createdAt() != null ? d.createdAt() : LocalDateTime.now();
        return switch (role) {
            case "SELLER" -> new Seller(d.id(), created, d.username(), d.email(), "***", role,
                    new ArrayList<>(), 0.0);
            case "ADMIN"  -> new Admin(d.id(), created, d.username(), d.email(), "***", role,
                    d.adminLevel() == null ? "STANDARD" : d.adminLevel());
            default       -> new Bidder(d.id(), created, d.username(), d.email(), "***", role);
        };
    }

    /**
     * Trả về chuỗi rỗng nếu đầu vào {@code null}, ngược lại trả nguyên chuỗi.
     * Dùng để chuẩn hoá trường text trong DTO trước khi truyền vào constructor
     * của entity (vốn không nhận {@code null}).
     *
     * @param s chuỗi có thể {@code null}
     * @return chuỗi an toàn (không bao giờ {@code null})
     */
    private static String nullSafeStr(String s) { return s == null ? "" : s; }

    /**
     * Trả về {@code 0} nếu đầu vào {@code null}, ngược lại unbox về {@code int}.
     * Dùng để chuẩn hoá trường số nguyên trong DTO trước khi truyền vào
     * constructor của entity (chỉ chấp nhận primitive {@code int}).
     *
     * @param i Integer có thể {@code null}
     * @return giá trị {@code int} an toàn
     */
    private static int nullSafeInt(Integer i) { return i == null ? 0 : i; }
}
