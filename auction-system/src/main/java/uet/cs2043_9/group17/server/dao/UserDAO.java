package uet.cs2043_9.group17.server.dao;

import uet.cs2043_9.group17.model.entity.User;

import java.util.List;
import java.util.Optional;

/**
 * Hợp đồng truy vấn dữ liệu cho bảng {@code users}.
 * <p>
 * Đây là interface — implementation cụ thể (JDBC, sau này có thể là JPA hoặc mock)
 * nằm ở package {@code server.dao.impl}. Tầng REST và Socket chỉ phụ thuộc vào
 * interface này, không phụ thuộc vào chi tiết kết nối DB.
 * </p>
 */
public interface UserDAO {

    Optional<User> findById(String uid);

    Optional<User> findByUsername(String username);

    /** Validate đăng nhập. Trả về User nếu khớp, empty nếu sai mật khẩu hoặc không tồn tại. */
    Optional<User> validateLogin(String username, String rawPassword);

    boolean insert(User user, String rawPassword);

    /** Đổi role (ADMIN dùng). */
    boolean updateRole(String uid, String newRole);

    /** Đặt cờ đình chỉ tài khoản (ADMIN dùng). */
    boolean setSuspended(String uid, boolean suspended);

    List<User> findAll();

    boolean usernameExists(String username);

    boolean emailExists(String email);
}
