package uet.cs2043_9.group17.server.dao.impl;

import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.dao.BidDAO;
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
 * Implementation JDBC cho {@link BidDAO}.
 */
public class BidDAOJdbc implements BidDAO {

    private static final Logger LOG = Logger.getLogger(BidDAOJdbc.class.getName());

    private final ConnectionPool pool;
    private final UserDAO userDAO;

    /**
     * Khởi tạo DAO lịch sử bid.
     * <p>
     * {@link UserDAO} cần để hydrate đối tượng {@code Bidder} cho mỗi
     * {@link uet.cs2043_9.group17.model.entity.BidTransaction} đọc lên từ DB
     * — bảng {@code bids} chỉ lưu {@code bidderId} chứ không nhúng username/email.
     * </p>
     *
     * @param pool    nguồn kết nối DB
     * @param userDAO DAO user — load Bidder cho mỗi bid record
     */
    public BidDAOJdbc(ConnectionPool pool, UserDAO userDAO) {
        this.pool = pool;
        this.userDAO = userDAO;
    }

    @Override
    public List<BidTransaction> findByAuctionId(String auctionId) {
        List<BidTransaction> out = new ArrayList<>();
        String sql = "SELECT * FROM bid_transactions WHERE auctionId = ? ORDER BY timestamp ASC";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, auctionId);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    String txId      = rs.getString("transactionId");
                    String bidderId  = rs.getString("bidderId");
                    double amount    = rs.getDouble("amount");
                    boolean isAuto   = rs.getBoolean("isAutoBid");
                    String status    = rs.getString("status");
                    Timestamp ts     = rs.getTimestamp("timestamp");
                    LocalDateTime t  = ts == null ? LocalDateTime.now() : ts.toLocalDateTime();

                    Optional<User> u = userDAO.findById(bidderId);
                    Bidder bidder = (u.isPresent() && u.get() instanceof Bidder b) ? b : null;

                    out.add(new BidTransaction(txId, bidder, amount, isAuto, status, t));
                }
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "findByAuctionId bid error", e);
        }
        return out;
    }

    @Override
    public boolean insert(String auctionId, BidTransaction bid) {
        String sql = """
                INSERT INTO bid_transactions
                  (transactionId, auctionId, bidderId, amount, isAutoBid, status, timestamp)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            String txId = (bid.getTransactionId() == null) ? UUID.randomUUID().toString() : bid.getTransactionId();
            p.setString(1, txId);
            p.setString(2, auctionId);
            p.setString(3, bid.getBidder() != null ? bid.getBidder().getId() : null);
            p.setDouble(4, bid.getAmount());
            p.setBoolean(5, bid.isAutoBid());
            p.setString(6, bid.getStatus());
            p.setTimestamp(7, Timestamp.valueOf(
                    bid.getTimestamp() != null ? bid.getTimestamp() : LocalDateTime.now()));
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "insert bid error", e);
            return false;
        }
    }

    @Override
    public int countByAuctionId(String auctionId) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(
                     "SELECT COUNT(*) FROM bid_transactions WHERE auctionId = ?")) {
            p.setString(1, auctionId);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "count bid error", e);
            return 0;
        }
    }

    @Override
    public boolean markOutbid(String auctionId, double newWinningAmount) {
        String sql = "UPDATE bid_transactions SET status = 'OUTBID' " +
                     "WHERE auctionId = ? AND amount < ? AND status = 'VALID'";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, auctionId);
            p.setDouble(2, newWinningAmount);
            p.executeUpdate();
            return true;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "markOutbid error", e);
            return false;
        }
    }
}
