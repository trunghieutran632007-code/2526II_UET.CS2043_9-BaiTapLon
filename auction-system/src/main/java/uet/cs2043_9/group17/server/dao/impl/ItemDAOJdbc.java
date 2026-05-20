package uet.cs2043_9.group17.server.dao.impl;

import uet.cs2043_9.group17.model.entity.Art;
import uet.cs2043_9.group17.model.entity.Electronics;
import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.Vehicle;
import uet.cs2043_9.group17.server.dao.ItemDAO;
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
 * Implementation JDBC cho {@link ItemDAO}.
 * <p>
 * Bảng {@code items} gộp cả 3 loại (Art/Electronics/Vehicle), phân biệt qua
 * cột {@code category}. Khi map ResultSet → entity, dùng switch để gọi đúng
 * constructor.
 * </p>
 */
public class ItemDAOJdbc implements ItemDAO {

    private static final Logger LOG = Logger.getLogger(ItemDAOJdbc.class.getName());

    private final ConnectionPool pool;

    /**
     * Khởi tạo DAO vật phẩm với connection pool dùng chung.
     * <p>
     * Không cần DAO khác làm phụ thuộc vì bảng {@code items} self-contained —
     * mọi cột (kể cả các trường đặc thù của Art/Electronics/Vehicle) đều nằm
     * trong cùng một bảng.
     * </p>
     *
     * @param pool nguồn kết nối DB
     */
    public ItemDAOJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public Optional<Item> findById(String id) {
        String sql = "SELECT * FROM items WHERE id = ?";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, id);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? Optional.of(mapItem(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "findById item error: " + id, e);
            return Optional.empty();
        }
    }

    @Override
    public List<Item> findBySellerId(String sellerId) {
        List<Item> out = new ArrayList<>();
        String sql = "SELECT * FROM items WHERE sellerId = ? ORDER BY createdAt DESC";
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, sellerId);
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) out.add(mapItem(rs));
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "findBySellerId error: " + sellerId, e);
        }
        return out;
    }

    @Override
    public boolean insert(Item item) {
        // Cần sellerId từ tầng service — interface không có; tạm tham số hóa qua property
        // setSellerIdHint trên item (xem note dưới). Tránh sửa entity, ta dùng overload riêng.
        throw new UnsupportedOperationException(
                "Dùng insertForSeller(item, sellerId) — Item entity hiện không lưu sellerId");
    }

    /**
     * Variant dùng được trong code thật: cần truyền sellerId vì entity {@link Item}
     * không có trường này (sellerId chỉ tồn tại ở DB).
     */
    public boolean insertForSeller(Item item, String sellerId) {
        String sql = """
                INSERT INTO items
                  (id, sellerId, name, description, imageUrl, `condition`, category,
                   artist, artYear, medium,
                   brand, model, warrantyMonths,
                   make, vehicleModel, vehicleYear, mileage, createdAt)
                VALUES (?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?,
                        ?, ?, ?,
                        ?, ?, ?, ?, ?)
                """;
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            String id = (item.getId() == null || "0".equals(item.getId()))
                    ? UUID.randomUUID().toString()
                    : item.getId();
            p.setString(1, id);
            p.setString(2, sellerId);
            p.setString(3, item.getName());
            p.setString(4, item.getDescription());
            p.setString(5, item.getImageUrl());
            p.setString(6, item.getCondition());
            p.setString(7, item.getCategory());

            // Art-specific
            if (item instanceof Art a) {
                p.setString(8, a.getArtist());
                p.setObject(9, a.getYear());
                p.setString(10, a.getMedium());
            } else {
                p.setNull(8, java.sql.Types.VARCHAR);
                p.setNull(9, java.sql.Types.INTEGER);
                p.setNull(10, java.sql.Types.VARCHAR);
            }

            // Electronics-specific
            if (item instanceof Electronics e) {
                p.setString(11, e.getBrand());
                p.setString(12, e.getModel());
                p.setObject(13, e.getWarrantyMonths());
            } else {
                p.setNull(11, java.sql.Types.VARCHAR);
                p.setNull(12, java.sql.Types.VARCHAR);
                p.setNull(13, java.sql.Types.INTEGER);
            }

            // Vehicle-specific
            if (item instanceof Vehicle v) {
                p.setString(14, v.getMake());
                p.setString(15, v.getModel());
                p.setObject(16, v.getYear());
                p.setObject(17, v.getMileage());
            } else {
                p.setNull(14, java.sql.Types.VARCHAR);
                p.setNull(15, java.sql.Types.VARCHAR);
                p.setNull(16, java.sql.Types.INTEGER);
                p.setNull(17, java.sql.Types.INTEGER);
            }

            p.setTimestamp(18, Timestamp.valueOf(
                    item.getCreatedAt() != null ? item.getCreatedAt() : LocalDateTime.now()));

            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "insert item error: " + item.getName(), e);
            return false;
        }
    }

    @Override
    public boolean update(Item item) {
        // Cập nhật cả common field lẫn type-specific theo subclass thật.
        String sql = """
                UPDATE items SET
                  name = ?, description = ?, imageUrl = ?, `condition` = ?,
                  artist = ?, artYear = ?, medium = ?,
                  brand = ?, model = ?, warrantyMonths = ?,
                  make = ?, vehicleModel = ?, vehicleYear = ?, mileage = ?
                WHERE id = ?
                """;
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, item.getName());
            p.setString(2, item.getDescription());
            p.setString(3, item.getImageUrl());
            p.setString(4, item.getCondition());

            if (item instanceof Art a) {
                p.setString(5, a.getArtist());
                p.setObject(6, a.getYear());
                p.setString(7, a.getMedium());
            } else {
                p.setNull(5, java.sql.Types.VARCHAR);
                p.setNull(6, java.sql.Types.INTEGER);
                p.setNull(7, java.sql.Types.VARCHAR);
            }

            if (item instanceof Electronics e) {
                p.setString(8, e.getBrand());
                p.setString(9, e.getModel());
                p.setObject(10, e.getWarrantyMonths());
            } else {
                p.setNull(8, java.sql.Types.VARCHAR);
                p.setNull(9, java.sql.Types.VARCHAR);
                p.setNull(10, java.sql.Types.INTEGER);
            }

            if (item instanceof Vehicle v) {
                p.setString(11, v.getMake());
                p.setString(12, v.getModel());
                p.setObject(13, v.getYear());
                p.setObject(14, v.getMileage());
            } else {
                p.setNull(11, java.sql.Types.VARCHAR);
                p.setNull(12, java.sql.Types.VARCHAR);
                p.setNull(13, java.sql.Types.INTEGER);
                p.setNull(14, java.sql.Types.INTEGER);
            }

            p.setString(15, item.getId());
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "update item error", e);
            return false;
        }
    }

    /** Trả về sellerId của một item — dùng để check quyền sửa/xóa. */
    public Optional<String> findSellerId(String itemId) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement("SELECT sellerId FROM items WHERE id = ?")) {
            p.setString(1, itemId);
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? Optional.ofNullable(rs.getString(1)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "findSellerId error", e);
            return Optional.empty();
        }
    }

    @Override
    public boolean delete(String id) {
        try (Connection c = pool.getConnection();
             PreparedStatement p = c.prepareStatement("DELETE FROM items WHERE id = ?")) {
            p.setString(1, id);
            return p.executeUpdate() > 0;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "delete item error", e);
            return false;
        }
    }

    // ===== mapping =====

    private Item mapItem(ResultSet rs) throws SQLException {
        String id        = rs.getString("id");
        String name      = rs.getString("name");
        String desc      = rs.getString("description");
        String img       = rs.getString("imageUrl");
        String cond      = rs.getString("condition");
        String category  = rs.getString("category");
        Timestamp ts     = rs.getTimestamp("createdAt");
        LocalDateTime ca = ts == null ? LocalDateTime.now() : ts.toLocalDateTime();

        return switch (category == null ? "" : category.toUpperCase()) {
            case "ART" -> new Art(id, ca, name, desc, img, cond,
                    rs.getString("artist"),
                    rs.getInt("artYear"),
                    rs.getString("medium"));
            case "ELECTRONICS" -> new Electronics(id, ca, name, desc, img, cond,
                    rs.getString("brand"),
                    rs.getString("model"),
                    rs.getInt("warrantyMonths"));
            case "VEHICLE" -> new Vehicle(id, ca, name, desc, img, cond,
                    rs.getString("make"),
                    rs.getString("vehicleModel"),
                    rs.getInt("vehicleYear"),
                    rs.getInt("mileage"));
            default -> throw new SQLException("Unknown item category: " + category);
        };
    }
}
