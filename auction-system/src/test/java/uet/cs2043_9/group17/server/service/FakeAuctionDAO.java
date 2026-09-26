package uet.cs2043_9.group17.server.service;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.server.dao.AuctionDAO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * {@link AuctionDAO} trong bộ nhớ cho test: ghi lại mọi lượt update để kiểm tra, và
 * có thể "chứa" vài dòng bảng {@code auctions} để test việc nạp phiên từ DB.
 */
class FakeAuctionDAO implements AuctionDAO {

    /** Một lượt gọi {@link #updatePriceAndLeader}. */
    record PriceWrite(String auctionId, double price, String leaderId, AuctionStatus status) { }

    /** Một dòng bảng {@code auctions} (chỉ các cột test cần; startPrice = reservePrice = 100). */
    private static final class Row {
        final String id;
        final LocalDateTime start;
        final LocalDateTime end;
        final double price;
        final Bidder leader;
        volatile AuctionStatus status;

        Row(String id, AuctionStatus status, LocalDateTime start, LocalDateTime end,
            double price, Bidder leader) {
            this.id = id;
            this.status = status;
            this.start = start;
            this.end = end;
            this.price = price;
            this.leader = leader;
        }
    }

    final List<PriceWrite> priceWrites = new CopyOnWriteArrayList<>();
    /** Các lượt {@link #updateStatus}, dạng {@code "auctionId=STATUS"}. */
    final List<String> statusWrites = new CopyOnWriteArrayList<>();
    /** Số lần {@link #findById} thực sự dựng Auction từ "DB". */
    final AtomicInteger loads = new AtomicInteger();
    /** Giả lập độ trễ truy vấn DB của {@link #findById} (ms). */
    volatile long loadDelayMillis = 0;

    private final Map<String, Row> rows = new ConcurrentHashMap<>();

    void putRow(String id, AuctionStatus status, LocalDateTime start, LocalDateTime end,
                double price, Bidder leader) {
        rows.put(id, new Row(id, status, start, end, price, leader));
    }

    /** Trạng thái đang lưu trong "DB" của một phiên. */
    AuctionStatus dbStatus(String id) {
        return rows.get(id).status;
    }

    /** Dựng lại Auction theo đúng các bước của {@code AuctionDAOJdbc.mapAuction}. */
    private static Auction load(Row r) {
        Auction a = new Auction(r.id, 100, 100, r.start, r.end);
        if (r.status != AuctionStatus.OPEN) a.setStatus(r.status);
        a.setCurrentPrice(r.price);
        if (r.leader != null) a.setCurrentLeader(r.leader);
        return a;
    }

    @Override
    public Optional<Auction> findById(String auctionId) {
        Row r = rows.get(auctionId);
        if (r == null) return Optional.empty();
        loads.incrementAndGet();
        if (loadDelayMillis > 0) {
            try {
                Thread.sleep(loadDelayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return Optional.of(load(r));
    }

    @Override
    public List<Auction> findAll() {
        return rows.values().stream().map(FakeAuctionDAO::load).toList();
    }

    @Override
    public List<Auction> findByStatus(AuctionStatus status) {
        return rows.values().stream().filter(r -> r.status == status).map(FakeAuctionDAO::load).toList();
    }

    @Override
    public List<Auction> findBySellerId(String sellerId) {
        return List.of();
    }

    @Override
    public boolean insert(Auction auction) {
        return true;
    }

    @Override
    public boolean updatePriceAndLeader(String auctionId, double currentPrice,
                                        String currentLeaderId, AuctionStatus status) {
        priceWrites.add(new PriceWrite(auctionId, currentPrice, currentLeaderId, status));
        return true;
    }

    @Override
    public boolean updateEndTime(String auctionId, LocalDateTime newEndTime) {
        return true;
    }

    @Override
    public boolean updateStatus(String auctionId, AuctionStatus status) {
        statusWrites.add(auctionId + "=" + status);
        Row r = rows.get(auctionId);
        if (r != null) r.status = status;
        return true;
    }
}
