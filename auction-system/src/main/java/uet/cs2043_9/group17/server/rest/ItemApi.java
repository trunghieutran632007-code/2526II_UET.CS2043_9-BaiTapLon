package uet.cs2043_9.group17.server.rest;

import uet.cs2043_9.group17.factory.ArtFactory;
import uet.cs2043_9.group17.factory.BaseItemFactory;
import uet.cs2043_9.group17.factory.ElectronicsFactory;
import uet.cs2043_9.group17.factory.VehicleFactory;
import uet.cs2043_9.group17.model.entity.Art;
import uet.cs2043_9.group17.model.entity.Electronics;
import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.Vehicle;
import uet.cs2043_9.group17.server.dao.ItemDAO;
import uet.cs2043_9.group17.server.dao.impl.ItemDAOJdbc;
import uet.cs2043_9.group17.server.service.SessionManager;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Endpoint quản lý vật phẩm. Dùng Factory pattern hiện có để tạo subclass đúng.
 * <ul>
 *   <li>{@code GET    /items?seller={id}} — danh sách vật phẩm của Seller</li>
 *   <li>{@code POST   /items}             — tạo vật phẩm mới</li>
 *   <li>{@code DELETE /items/{id}}        — xóa</li>
 * </ul>
 */
public class ItemApi {

    private final ItemDAOJdbc itemDAO; // dùng concrete vì cần insertForSeller
    private final SessionManager sessions;

    /**
     * Khởi tạo handler cho nhóm endpoint quản lý vật phẩm.
     * <p>
     * Tham số khai báo là {@link ItemDAO} (interface) nhưng bên trong sẽ
     * downcast về {@link ItemDAOJdbc} để gọi {@code insertForSeller} /
     * {@code findSellerId} — hai method này nằm trên impl chứ chưa được kéo
     * lên interface. Nếu truyền vào instance không phải {@code ItemDAOJdbc},
     * constructor sẽ ném {@link IllegalArgumentException} ngay lúc wire-up
     * (fail-fast trong {@code ServerMain}).
     * </p>
     *
     * @param itemDAO  DAO item — <b>phải là</b> instance của {@link ItemDAOJdbc}
     * @param sessions xác thực token
     * @throws IllegalArgumentException nếu {@code itemDAO} không phải {@code ItemDAOJdbc}
     */
    public ItemApi(ItemDAO itemDAO, SessionManager sessions) {
        if (!(itemDAO instanceof ItemDAOJdbc concrete)) {
            throw new IllegalArgumentException("ItemApi cần ItemDAOJdbc concrete");
        }
        this.itemDAO = concrete;
        this.sessions = sessions;
    }

    /**
     * Gắn 4 route quản lý vật phẩm vào {@link RestServer}.
     * <ul>
     *   <li>{@code GET    /items?seller={id}} → {@link #list}   — list theo seller</li>
     *   <li>{@code POST   /items}             → {@link #create} — Factory + insert</li>
     *   <li>{@code PUT    /items/{id}}        → {@link #update} — chỉ chủ sở hữu</li>
     *   <li>{@code DELETE /items/{id}}        → {@link #delete} — chỉ chủ sở hữu</li>
     * </ul>
     *
     * @param rest {@link RestServer} dùng chung
     */
    public void register(RestServer rest) {
        rest.get   ("/items",        this::list);
        rest.post  ("/items",        this::create);
        rest.put   ("/items/{id}",   this::update);
        rest.delete("/items/{id}",   this::delete);
    }

    /**
     * Handler cho {@code GET /items?seller={id}} — list item theo seller.
     * <p>
     * Bắt buộc có query param {@code seller}; nếu thiếu hoặc rỗng → 400. Trả
     * mảng (có thể rỗng) các {@link Dto.ItemDto}.
     * </p>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi ghi response
     */
    private void list(RestServer.Ctx ctx) throws IOException {
        String sellerId = ctx.queryParam("seller");
        if (sellerId == null || sellerId.isBlank()) {
            ctx.badRequest("Cần query param ?seller=...");
            return;
        }
        List<Item> items = itemDAO.findBySellerId(sellerId);
        List<Dto.ItemDto> dtos = items.stream().map(Dto.ItemDto::of).collect(Collectors.toList());
        ctx.json(200, dtos);
    }

    /**
     * Handler cho {@code POST /items} — tạo item mới.
     * <p>
     * Quy trình:
     * </p>
     * <ol>
     *   <li>Auth: verify token → 401.</li>
     *   <li>Validate body: phải có {@code name} + {@code category} → 400.</li>
     *   <li>Theo {@code category} (ART/ELECTRONICS/VEHICLE), chọn đúng
     *       {@link BaseItemFactory} subclass để dựng entity. Category lạ → 400.</li>
     *   <li>Lấy {@code sellerId}: ưu tiên từ body (nếu có), fallback về caller.
     *       Insert qua {@link ItemDAOJdbc#insertForSeller} → 500 nếu DB lỗi.</li>
     *   <li>Trả 201 với DTO của item vừa tạo.</li>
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
        Dto.CreateItemRequest req = ctx.bodyAs(Dto.CreateItemRequest.class);
        if (req == null || req.name() == null || req.category() == null) {
            ctx.badRequest("Thiếu name/category");
            return;
        }

        String category = req.category().toUpperCase();
        BaseItemFactory factory = switch (category) {
            case "ART"         -> new ArtFactory(req.name(), req.description(), req.imageUrl(),
                    req.condition(),
                    nullSafeStr(req.artist()),
                    nullSafeInt(req.artYear()),
                    nullSafeStr(req.medium()));
            case "ELECTRONICS" -> new ElectronicsFactory(req.name(), req.description(), req.imageUrl(),
                    req.condition(),
                    nullSafeStr(req.brand()),
                    nullSafeStr(req.electronicsModel()),
                    nullSafeInt(req.warrantyMonths()));
            case "VEHICLE"     -> new VehicleFactory(req.name(), req.description(), req.imageUrl(),
                    req.condition(),
                    nullSafeStr(req.make()),
                    nullSafeStr(req.vehicleModel()),
                    nullSafeInt(req.vehicleYear()),
                    nullSafeInt(req.mileage()));
            default            -> null;
        };
        if (factory == null) {
            ctx.badRequest("Category phải là ART/ELECTRONICS/VEHICLE");
            return;
        }

        Item item = factory.createItem();
        String sellerId = req.sellerId() != null ? req.sellerId() : caller.get();
        boolean ok = itemDAO.insertForSeller(item, sellerId);
        if (!ok) {
            ctx.serverError("Không tạo được vật phẩm");
            return;
        }
        ctx.json(201, Dto.ItemDto.of(item));
    }

    /**
     * Handler cho {@code DELETE /items/{id}} — xoá item.
     * <p>
     * Quy trình:
     * </p>
     * <ol>
     *   <li>Auth: verify token → 401.</li>
     *   <li>Tra cứu owner của item qua {@link ItemDAOJdbc#findSellerId} → 404
     *       nếu item không tồn tại.</li>
     *   <li>Caller phải là owner → 403 nếu không (Admin hiện <i>không</i> được
     *       phép xoá item của Seller khác — có thể nới sau).</li>
     *   <li>Xoá ở DB qua {@link ItemDAOJdbc#delete}.</li>
     * </ol>
     *
     * @param ctx context của request
     * @throws IOException nếu lỗi ghi response
     */
    private void delete(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        var caller = sessions.verifyToken(token);
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return;
        }
        String itemId = ctx.pathParam("id");
        Optional<String> ownerId = itemDAO.findSellerId(itemId);
        if (ownerId.isEmpty()) {
            ctx.notFound("Item không tồn tại");
            return;
        }
        if (!ownerId.get().equals(caller.get())) {
            ctx.forbidden("Chỉ chủ vật phẩm được xóa");
            return;
        }
        boolean ok = itemDAO.delete(itemId);
        ctx.json(ok ? 200 : 404,
                ok ? Dto.SuccessResponse.ok("Đã xóa") : new Dto.ErrorResponse("NOT_FOUND", "Không tồn tại"));
    }

    /**
     * Cập nhật vật phẩm. Chỉ chủ sở hữu (sellerId) được phép sửa.
     * Body: {@link Dto.CreateItemRequest} (dùng lại schema). Category KHÔNG được đổi —
     * nếu cần đổi loại, phải xóa rồi tạo lại để giữ tính nhất quán schema.
     */
    private void update(RestServer.Ctx ctx) throws IOException {
        String token = ctx.header("X-Auth-Token");
        var caller = sessions.verifyToken(token);
        if (caller.isEmpty()) {
            ctx.unauthorized("Token không hợp lệ");
            return;
        }
        String itemId = ctx.pathParam("id");

        Optional<String> ownerId = itemDAO.findSellerId(itemId);
        if (ownerId.isEmpty()) {
            ctx.notFound("Item không tồn tại");
            return;
        }
        if (!ownerId.get().equals(caller.get())) {
            ctx.forbidden("Chỉ chủ vật phẩm được sửa");
            return;
        }

        Optional<Item> oldItem = itemDAO.findById(itemId);
        if (oldItem.isEmpty()) {
            ctx.notFound("Item không tồn tại");
            return;
        }

        Dto.CreateItemRequest req = ctx.bodyAs(Dto.CreateItemRequest.class);
        if (req == null || req.name() == null) {
            ctx.badRequest("Thiếu name");
            return;
        }

        // Dùng lại category + id + createdAt cũ — không cho đổi loại item qua PUT
        String category = oldItem.get().getCategory();
        LocalDateTime createdAt = oldItem.get().getCreatedAt() != null
                ? oldItem.get().getCreatedAt() : LocalDateTime.now();

        Item newItem = switch (category == null ? "" : category.toUpperCase()) {
            case "ART" -> new Art(itemId, createdAt,
                    req.name(), req.description(), req.imageUrl(), req.condition(),
                    nullSafeStr(req.artist()),
                    nullSafeInt(req.artYear()),
                    nullSafeStr(req.medium()));
            case "ELECTRONICS" -> new Electronics(itemId, createdAt,
                    req.name(), req.description(), req.imageUrl(), req.condition(),
                    nullSafeStr(req.brand()),
                    nullSafeStr(req.electronicsModel()),
                    nullSafeInt(req.warrantyMonths()));
            case "VEHICLE" -> new Vehicle(itemId, createdAt,
                    req.name(), req.description(), req.imageUrl(), req.condition(),
                    nullSafeStr(req.make()),
                    nullSafeStr(req.vehicleModel()),
                    nullSafeInt(req.vehicleYear()),
                    nullSafeInt(req.mileage()));
            default -> null;
        };
        if (newItem == null) {
            ctx.serverError("Item cũ có category không hợp lệ: " + category);
            return;
        }

        boolean ok = itemDAO.update(newItem);
        if (!ok) {
            ctx.serverError("Không cập nhật được vật phẩm");
            return;
        }
        ctx.json(200, Dto.ItemDto.of(newItem));
    }

    private static String nullSafeStr(String s) { return s == null ? "" : s; }
    private static int nullSafeInt(Integer i) { return i == null ? 0 : i; }
}
