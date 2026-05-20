package uet.cs2043_9.group17.server.dao.impl;

import uet.cs2043_9.group17.model.entity.AutoBidConfig;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.dao.AutoBidConfigDAO;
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
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Implementation JDBC cho {@link AutoBidConfigDAO}.
 * <p>
 * UPSERT theo cặp (auctionId, bidderId): nếu đã có bản ghi thì UPDATE,
 * ngược lại INSERT. Dùng 2 statement thay vì {@code ON DUPLICATE KEY UPDATE}
 * vì schema hiện tại không có UNIQUE constraint trên (auctionId, bidderId).
 * </p>
 */
public class AutoBidConfigDAOJdbc implements AutoBidConfigDAO {

    private static final Logger LOG = Logger.getLogger(AutoBidConfigDAOJdbc.class.getName());

    private final ConnectionPool pool;
    private final UserDAO userDAO;

    /**
     * Khởi tạo DAO cấu hình Auto-bid.
     * <p>
     * Cần {@link UserDAO} để khi load lại config từ DB có thể hydrate đầy đủ
     * đối tượng {@code Bidder} (chứ không chỉ giữ {@code bidderId}). Như vậy
     * {@link uet.cs2043_9.group17.server.service.AutoBidManager} dùng config
     * có thể gọi {@code config.getBidder()} trực tiếp.
     * </p>
     *
     * @param pool    nguồn kết nối DB
     * @param userDAO DAO user — load Bidder gắn vào AutoBidConfig
     */
    public AutoBidConfigDAOJdbc(ConnectionPool pool, UserDAO userDAO) {
        this.pool = pool;
        this.userDAO = userDAO;
    }

    @Override
    public List<AutoBidConfig> findByAuctionId(String auctionId) {
        List<AutoBidConfig> out = new ArrayList<>();
        String sql = "SELECT * FROM auto_bid_configs WHERE auctionId = ? ORDER BY registeredAt ASC";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, auctionId);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    AutoBidConfig cfg = map(rs);
                    if (cfg != null) out.add(cfg);
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "findByAuctionId error: " + auctionId, e);
        }
        return out;
    }

    @Override
    public Optional<AutoBidConfig> find(String auctionId, String bidderId) {
        String sql = "SELECT * FROM auto_bid_configs WHERE auctionId = ? AND bidderId = ?";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, auctionId);
            p.setString(2, bidderId);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? Optional.ofNullable(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "find AutoBidConfig error", e);
            return Optional.empty();
        }
    }

    @Override
    public boolean upsert(String auctionId, AutoBidConfig config) {
        if (config == null || config.getBidder() == null) return false;
        Optional<AutoBidConfig> existing = find(auctionId, config.getBidder().getId());
        if (existing.isPresent()) {
            String sql = "UPDATE auto_bid_configs SET maxBid = ?, increment = ?, registeredAt = ? "
                    + "WHERE auctionId = ? AND bidderId = ?";
            try (Connection c = pool.getConnection();
                 PreparedStatement p = c.prepareStatement(sql)) {
                p.setDouble(1, config.getMaxBid());
                p.setDouble(2, config.getIncrement());
                p.setTimestamp(3, Timestamp.valueOf(
                        config.getRegisteredAt() != null ? config.getRegisteredAt() : LocalDateTime.now()));
                p.setString(4, auctionId);
                p.setString(5, config.getBidder().getId());
                return p.executeUpdate() > 0;
            } catch (SQLException e) {
                LOG.log(Level.SEVERE, "update AutoBidConfig error", e);
                return false;
            }
        }
        String sql = "INSERT INTO auto_bid_configs (id, auctionId, bidderId, maxBid, increment, registeredAt) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, UUID.randomUUID().toString());
            p.setString(2, auctionId);
            p.setString(3, config.getBidder().getId());
            p.setDouble(4, config.getMaxBid());
            p.setDouble(5, config.getIncrement());
            p.setTimestamp(6, Timestamp.valueOf(
                    config.getRegisteredAt() != null ? config.getRegisteredAt() : LocalDateTime.now()));
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "insert AutoBidConfig error", e);
            return false;
        }
    }

    @Override
    public boolean delete(String auctionId, String bidderId) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(
                     "DELETE FROM auto_bid_configs WHERE auctionId = ? AND bidderId = ?")) {
            p.setString(1, auctionId);
            p.setString(2, bidderId);
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "delete AutoBidConfig error", e);
            return false;
        }
    }

    private AutoBidConfig map(ResultSet rs) throws SQLException {
        String bidderId = rs.getString("bidderId");
        Optional<User> u = userDAO.findById(bidderId);
        if (u.isEmpty() || !(u.get() instanceof Bidder bidder)) {
            LOG.log(Level.WARNING, "AutoBidConfig refers to missing bidder: " + bidderId);
            return null;
        }
        double maxBid = rs.getDouble("maxBid");
        double increment = rs.getDouble("increment");
        Timestamp ts = rs.getTimestamp("registeredAt");
        LocalDateTime registered = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();
        return new AutoBidConfig(bidder, maxBid, increment, registered);
    }
}
