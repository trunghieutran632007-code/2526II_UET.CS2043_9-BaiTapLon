package uet.cs2043_9.group17.server.dao;

import uet.cs2043_9.group17.model.entity.Item;

import java.util.List;
import java.util.Optional;

/**
 * Hợp đồng truy vấn cho bảng {@code items}.
 * <p>
 * Bảng items chứa cả 3 loại (Art, Electronics, Vehicle) phân biệt qua cột
 * {@code category}. Khi load, impl phải dùng {@code uet.cs2043_9.group17.factory}
 * để tạo đúng subclass.
 * </p>
 */
public interface ItemDAO {

    Optional<Item> findById(String id);

    List<Item> findBySellerId(String sellerId);

    boolean insert(Item item);

    boolean update(Item item);

    boolean delete(String id);
}
