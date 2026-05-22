package uet.cs2043_9.group17.server.service;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.observer.Observer;
import uet.cs2043_9.group17.server.dao.AuctionDAO;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cache các Auction đang được phục vụ để giữ identity giữa các request REST.
 * <p>
 * Lý do tồn tại: {@link Auction} dùng pattern Observer. Nếu mỗi REST request
 * load 1 instance mới, mọi observer đăng ký trước đó sẽ trỏ vào instance cũ
 * → realtime broadcast hỏng.
 * </p>
 * <p>
 * Registry lazy-load: lần đầu gọi {@link #get(String)} sẽ {@code findById}
 * qua DAO + gắn observer mặc định (vd {@code SocketBroadcaster}); lần sau
 * dùng cache. Khi muốn force-reload (DB bị sửa từ ngoài), gọi {@link #evict}.
 * </p>
 */
public class AuctionRegistry {

    private final AuctionDAO dao;
    private final List<Observer> defaultObservers;
    private final Map<String, Auction> cache = new ConcurrentHashMap<>();

    /** Constructor cũ — giữ tương thích với code đang dùng 1 observer (SocketBroadcaster). */
    public AuctionRegistry(AuctionDAO dao, Observer defaultObserver) {
        this(dao, defaultObserver == null ? List.of() : List.of(defaultObserver));
    }

    /** Constructor mới — nhận nhiều Observer cùng lúc (vd: SocketBroadcaster + AutoBidManager). */
    public AuctionRegistry(AuctionDAO dao, List<Observer> defaultObservers) {
        this.dao = dao;
        this.defaultObservers = defaultObservers == null ? List.of() : defaultObservers;
    }

    /** Convenience varargs để code wire ngắn gọn. */
    public AuctionRegistry(AuctionDAO dao, Observer... observers) {
        this(dao, observers == null ? List.of() : Arrays.asList(observers));
    }

    /** Lấy Auction đã cache hoặc load từ DB (kèm gắn observer). */
    public Optional<Auction> get(String auctionId) {
        Auction cached = cache.get(auctionId);
        if (cached != null) return Optional.of(cached);

        return dao.findById(auctionId).map(a -> {
            attachObservers(a);
            cache.putIfAbsent(auctionId, a);
            return cache.get(auctionId); //return cho LAMBDA
        });
    }

    /** Đăng ký một Auction vừa được tạo trong tiến trình hiện tại (vd qua POST /auctions). */
    public void register(Auction a) {
        if (a == null || a.getAuctionId() == null) return;
        attachObservers(a);
        cache.put(a.getAuctionId(), a);
    }

    private void attachObservers(Auction a) {
        for (Observer o : defaultObservers) {
            if (o != null) a.addObserver(o);
        }
    }

    /**
     * Xoá một Auction khỏi cache để buộc lần {@link #get} kế tiếp phải reload từ DB.
     * <p>
     * Dùng khi:
     * </p>
     * <ul>
     *   <li>Phiên đã kết thúc và không cần giữ trong RAM nữa.</li>
     *   <li>DB bị sửa từ ngoài tiến trình (vd: tool admin trực tiếp UPDATE bảng)
     *       → cache đang stale, cần buộc đọc lại.</li>
     * </ul>
     * <p>
     * <b>Cảnh báo:</b> các Observer (vd {@code SocketBroadcaster}) đã đăng ký
     * trên instance cũ sẽ <i>không</i> được di chuyển sang instance mới khi
     * reload. Lần {@link #get} kế tiếp sẽ gắn lại các Observer mặc định, nhưng
     * những Observer "tự đăng ký từ controller" (vd UI controller phía client)
     * sẽ phải subscribe lại qua kênh khác.
     * </p>
     *
     * @param auctionId mã phiên cần xoá khỏi cache
     */
    public void evict(String auctionId) {
        cache.remove(auctionId);
    }

    /**
     * Trả về số phiên đấu giá đang được cache trong registry.
     * <p>
     * Hữu ích cho healthcheck / monitoring (xem endpoint {@code /health} trong
     * {@code ServerMain}). Không phản ánh tổng số phiên trong DB — chỉ là số
     * phiên đã được truy cập ít nhất 1 lần kể từ khi server start.
     * </p>
     *
     * @return số entry hiện tại trong cache
     */
    public int size() { return cache.size(); }
}
