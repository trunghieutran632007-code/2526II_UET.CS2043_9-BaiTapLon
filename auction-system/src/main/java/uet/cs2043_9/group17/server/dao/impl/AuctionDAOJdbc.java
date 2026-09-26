package uet.cs2043_9.group17.server.dao.impl;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.dao.AuctionDAO;
import uet.cs2043_9.group17.server.dao.BidDAO;
import uet.cs2043_9.group17.server.dao.ItemDAO;
import uet.cs2043_9.group17.server.dao.UserDAO;
import uet.cs2043_9.group17.server.db.ConnectionPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Implementation JDBC cho {@link AuctionDAO}.
 * <p>
 * Khi load Auction: join với items + users để có cả Item và Seller, sau đó
 * gọi BidDAO để lấy danh sách bid. Trạng thái nội tại của {@link Auction}
 * được khôi phục qua setter mới {@code setStatus / setCurrentPrice /
 * setCurrentLeader / replaceBids}.
 * </p>
 */
public class AuctionDAOJdbc implements AuctionDAO {

    private static final Logger LOG = Logger.getLogger(AuctionDAOJdbc.class.getName());

    private final ConnectionPool pool;
    private final ItemDAO itemDAO;
    private final UserDAO userDAO;
    private final BidDAO bidDAO;

    /**
     * Khởi tạo DAO phiên đấu giá với các DAO phụ trợ.
     * <p>
     * Trái với pattern thông thường (DAO chỉ phụ thuộc ConnectionPool),
     * {@code AuctionDAOJdbc} cần các DAO khác để hydrate đầy đủ đối tượng
     * {@link Auction} sau mỗi {@code findById}: tải Item từ {@link ItemDAO},
     * Seller / current leader từ {@link UserDAO}, và lịch sử bid từ
     * {@link BidDAO}. Việc inject DAO giúp test có thể thay bằng mock dễ dàng.
     * </p>
     *
     * @param pool    nguồn kết nối DB dùng chung
     * @param itemDAO DAO item — load Item gắn vào Auction
     * @param userDAO DAO user — load Seller và Bidder dẫn đầu
     * @param bidDAO  DAO bid  — load lịch sử bid theo auctionId
     */
    public AuctionDAOJdbc(ConnectionPool pool, ItemDAO itemDAO, UserDAO userDAO, BidDAO bidDAO) {
        this.pool = pool;
        this.itemDAO = itemDAO;
        this.userDAO = userDAO;
        this.bidDAO = bidDAO;
    }

    @Override
    public Optional<Auction> findById(String auctionId) {
        return queryOne("SELECT * FROM auctions WHERE auctionId = ?", auctionId);
    }

    @Override
    public List<Auction> findAll() {
        return queryMany("SELECT * FROM auctions ORDER BY startTime DESC", null);
    }

    @Override
    public List<Auction> findByStatus(AuctionStatus status) {
        return queryMany("SELECT * FROM auctions WHERE status = ? ORDER BY startTime DESC", status.name());
    }

    @Override
    public List<Auction> findBySellerId(String sellerId) {
        return queryMany("SELECT * FROM auctions WHERE sellerId = ? ORDER BY startTime DESC", sellerId);
    }

    @Override
    public boolean insert(Auction a) {
        String sql = """
                INSERT INTO auctions
                  (auctionId, itemId, sellerId, startPrice, currentPrice, reservePrice,
                   status, currentLeaderId, startTime, endTime)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, a.getAuctionId());
            p.setString(2, a.getItem() != null ? a.getItem().getId() : null);
            p.setString(3, a.getSeller() != null ? a.getSeller().getId() : null);
            p.setDouble(4, a.getStartPrice());
            p.setDouble(5, a.getCurrentPrice());
            p.setDouble(6, a.getReservePrice());
            p.setString(7, a.getStatus().name());
            p.setString(8, a.getCurrentLeader() != null ? a.getCurrentLeader().getId() : null);
            p.setTimestamp(9, Timestamp.valueOf(a.getStartTime()));
            p.setTimestamp(10, Timestamp.valueOf(a.getEndTime()));
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "insert auction error", e);
            return false;
        }
    }

    @Override
    public boolean updatePriceAndLeader(String auctionId, double currentPrice,
                                        String currentLeaderId, AuctionStatus status) {
        // "currentPrice <= ?": bid thủ công (BidApi) và auto-bid engine ghi DB song song,
        // ngoài lock của phiên — lượt ghi của bid cũ hơn có thể tới sau và không được
        // đè giá/người dẫn đầu mới hơn (giá hợp lệ chỉ có tăng).
        // CASE: status đọc từ RAM lúc bid; nếu phiên đã kết thúc trước khi lượt ghi này
        // tới DB thì giữ nguyên trạng thái cuối, không kéo ngược về RUNNING.
        String sql = "UPDATE auctions SET currentPrice = ?, currentLeaderId = ?, "
                   + "status = CASE WHEN status IN ('FINISHED', 'CANCELED', 'PAID') THEN status ELSE ? END "
                   + "WHERE auctionId = ? AND currentPrice <= ?";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setDouble(1, currentPrice);
            p.setString(2, currentLeaderId);
            p.setString(3, status.name());
            p.setString(4, auctionId);
            p.setDouble(5, currentPrice);
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "updatePriceAndLeader error", e);
            return false;
        }
    }

    @Override
    public boolean updateEndTime(String auctionId, LocalDateTime newEndTime) {
        // Anti-sniping chỉ đẩy endTime về sau; lượt ghi tới trễ mang endTime cũ bị bỏ qua.
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(
                     "UPDATE auctions SET endTime = ? WHERE auctionId = ? AND endTime < ?")) {
            p.setTimestamp(1, Timestamp.valueOf(newEndTime));
            p.setString(2, auctionId);
            p.setTimestamp(3, Timestamp.valueOf(newEndTime));
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "updateEndTime error", e);
            return false;
        }
    }

    @Override
    public boolean updateStatus(String auctionId, AuctionStatus status) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement("UPDATE auctions SET status = ? WHERE auctionId = ?")) {
            p.setString(1, status.name());
            p.setString(2, auctionId);
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "updateStatus error", e);
            return false;
        }
    }

    // ===== helpers =====

    private Optional<Auction> queryOne(String sql, String param) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            if (param != null) p.setString(1, param);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? Optional.of(mapAuction(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "queryOne auction error", e);
            return Optional.empty();
        }
    }

    private List<Auction> queryMany(String sql, String param) {
        List<Auction> out = new ArrayList<>();
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            if (param != null) p.setString(1, param);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) out.add(mapAuction(rs));
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "queryMany auction error", e);
        }
        return out;
    }

    private Auction mapAuction(ResultSet rs) throws SQLException {
        String auctionId   = rs.getString("auctionId");
        String itemId      = rs.getString("itemId");
        String sellerId    = rs.getString("sellerId");
        double startPrice  = rs.getDouble("startPrice");
        double currPrice   = rs.getDouble("currentPrice");
        double reserveP    = rs.getDouble("reservePrice");
        String statusStr   = rs.getString("status");
        String leaderId    = rs.getString("currentLeaderId");
        LocalDateTime st   = rs.getTimestamp("startTime").toLocalDateTime();
        LocalDateTime et   = rs.getTimestamp("endTime").toLocalDateTime();

        // Constructor tự schedule task: nếu startTime đã qua, scheduler gọi start()
        // ngay → status RAM = RUNNING. Ta CHỈ override từ DB cho các trạng thái
        // terminal (RUNNING/FINISHED/CANCELED/PAID — đã được persist qua bid hoặc
        // close/cancel thủ công). Với OPEN — vốn chỉ là snapshot khởi tạo, không
        // bao giờ được persist khi auto-transition OPEN → RUNNING — để Auction
        // tự suy ra trạng thái hiện tại qua scheduler, tránh đè ngược RUNNING về OPEN.
        Auction a = new Auction(auctionId, startPrice, reserveP, st, et);

        // Khôi phục state từ DB
        AuctionStatus dbStatus = AuctionStatus.valueOf(statusStr);
        if (dbStatus != AuctionStatus.OPEN) {
            a.setStatus(dbStatus);
        }
        a.setCurrentPrice(currPrice);

        // Item + Seller (load qua DAO khác)
        Optional<Item> item = itemDAO.findById(itemId);
        item.ifPresent(a::setItem);

        Optional<User> sellerUser = userDAO.findById(sellerId);
        sellerUser.ifPresent(u -> {
            if (u instanceof Seller s) a.setSeller(s);
        });

        // Bids
        List<BidTransaction> bids = bidDAO.findByAuctionId(auctionId);
        a.replaceBids(bids);

        // Leader (lấy từ Bidder cuối cùng nếu có)
        if (leaderId != null) {
            Optional<User> leaderUser = userDAO.findById(leaderId);
            leaderUser.ifPresent(u -> {
                if (u instanceof Bidder b) a.setCurrentLeader(b);
            });
        }

        return a;
    }
}
