package uet.cs2043_9.group17.server.dao.impl;

import uet.cs2043_9.group17.model.entity.Admin;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;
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
 * Implementation JDBC cho {@link UserDAO}.
 * <p>
 * Lưu ý về mật khẩu: schema hiện tại lưu cột {@code password} dưới dạng plaintext
 * (tài khoản admin mẫu {@code 1234}). Để giữ tương thích với code cũ, impl này
 * cũng so sánh plaintext. Khi cần nâng cấp lên BCrypt (dep {@code jbcrypt} đã
 * có sẵn), chỉ cần sửa {@link #validateLogin} và {@link #insert}.
 * </p>
 */
public class UserDAOJdbc implements UserDAO {

    private static final Logger LOG = Logger.getLogger(UserDAOJdbc.class.getName());

    private final ConnectionPool pool;

    /**
     * Khởi tạo DAO user với connection pool dùng chung.
     * <p>
     * Bảng {@code users} dùng cột {@code role} ({@code ADMIN}/{@code SELLER}/
     * {@code BIDDER}) để phân biệt subclass — khi map ResultSet → entity,
     * impl sẽ instantiate đúng {@code Admin}/{@code Seller}/{@code Bidder}.
     * </p>
     *
     * @param pool nguồn kết nối DB
     */
    public UserDAOJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public Optional<User> findById(String uid) {
        return findOne("SELECT * FROM users WHERE uid = ?", uid);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return findOne("SELECT * FROM users WHERE username = ?", username);
    }

    @Override
    public Optional<User> validateLogin(String username, String rawPassword) {
        String sql = "SELECT * FROM users WHERE username = ? AND password = ?";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, username);
            p.setString(2, rawPassword);
            LOG.log(Level.INFO, "validateLogin: executing query for username=" + username);
            try (ResultSet rs = p.executeQuery()) {
                if (rs.next()) {
                    LOG.log(Level.INFO, "validateLogin: Found user " + username);
                    return Optional.of(mapUser(rs));
                }
                LOG.log(Level.WARNING, "validateLogin: No matching user found for " + username + " (checked password match)");
                return Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "validateLogin error for " + username + ": " + e.getMessage(), e);
            return Optional.empty();
        }
    }

    @Override
    public boolean insert(User user, String rawPassword) {
        String sql = "INSERT INTO users (uid, username, email, password, role, createdAt) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            String uid = (user.getId() == null || "0".equals(user.getId()))
                    ? UUID.randomUUID().toString()
                    : user.getId();
            p.setString(1, uid);
            p.setString(2, user.getUsername());
            p.setString(3, user.getEmail());
            p.setString(4, rawPassword);
            p.setString(5, user.getRole());
            p.setTimestamp(6, Timestamp.valueOf(
                    user.getCreatedAt() != null ? user.getCreatedAt() : LocalDateTime.now()));
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "insert user error: " + user.getUsername(), e);
            return false;
        }
    }

    @Override
    public boolean updateRole(String uid, String newRole) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement("UPDATE users SET role = ? WHERE uid = ?")) {
            p.setString(1, newRole);
            p.setString(2, uid);
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "updateRole error", e);
            return false;
        }
    }

    @Override
    public boolean setSuspended(String uid, boolean suspended) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement("UPDATE users SET suspended = ? WHERE uid = ?")) {
            p.setBoolean(1, suspended);
            p.setString(2, uid);
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "setSuspended error", e);
            return false;
        }
    }

    @Override
    public List<User> findAll() {
        List<User> out = new ArrayList<>();
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement("SELECT * FROM users ORDER BY createdAt DESC");
             ResultSet rs = p.executeQuery()) {
            while (rs.next()) out.add(mapUser(rs));
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "findAll users error", e);
        }
        return out;
    }

    @Override
    public boolean usernameExists(String username) {
        return countWhere("username", username) > 0;
    }

    @Override
    public boolean emailExists(String email) {
        return countWhere("email", email) > 0;
    }

    // ===== helpers =====

    private Optional<User> findOne(String sql, String param) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, param);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "findOne user error: " + param, e);
            return Optional.empty();
        }
    }

    private int countWhere(String col, String value) {
        String sql = "SELECT COUNT(*) FROM users WHERE " + col + " = ?";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, value);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "countWhere users error", e);
            return 0;
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        String id        = rs.getString("uid");
        String username  = rs.getString("username");
        String email     = rs.getString("email");
        String pwHash    = rs.getString("password");
        String role      = rs.getString("role");
        Timestamp ts     = rs.getTimestamp("createdAt");
        LocalDateTime ca = ts == null ? LocalDateTime.now() : ts.toLocalDateTime();

        boolean suspended = rs.getBoolean("suspended");

        User user = switch (role == null ? "BIDDER" : role.toUpperCase()) {
            case "SELLER" -> new Seller(id, ca, username, email, pwHash, role, new ArrayList<>(), 0.0);
            case "ADMIN"  -> {
                String level = rs.getString("adminLevel");
                yield new Admin(id, ca, username, email, pwHash, role, level == null ? "STANDARD" : level);
            }
            default       -> new Bidder(id, ca, username, email, pwHash, role);
        };
        user.setSuspended(suspended);
        return user;
    }
}
