package uet.cs2043_9.group17.server.dao;

import uet.cs2043_9.group17.model.entity.AutoBidConfig;

import java.util.List;
import java.util.Optional;

/**
 * Hợp đồng truy vấn cho bảng {@code auto_bid_configs}.
 * <p>
 * Mỗi {@link AutoBidConfig} ứng với một cặp (auctionId, bidderId): mỗi Bidder
 * chỉ có thể đăng ký một cấu hình Auto-bid duy nhất cho mỗi phiên. Khi
 * {@link #upsert} được gọi lần thứ hai, bản ghi cũ sẽ bị thay thế.
 * </p>
 */
public interface AutoBidConfigDAO {

    /** Lấy tất cả cấu hình của một phiên — dùng khi server khởi động hoặc reload. */
    List<AutoBidConfig> findByAuctionId(String auctionId);

    /** Lấy cấu hình của một Bidder cho một phiên cụ thể. */
    Optional<AutoBidConfig> find(String auctionId, String bidderId);

    /** Insert hoặc update — UPSERT theo cặp (auctionId, bidderId). */
    boolean upsert(String auctionId, AutoBidConfig config);

    /** Xóa cấu hình — gọi khi user tắt Auto-bid hoặc phiên đóng. */
    boolean delete(String auctionId, String bidderId);
}
