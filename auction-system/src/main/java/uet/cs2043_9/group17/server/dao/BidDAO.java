package uet.cs2043_9.group17.server.dao;

import uet.cs2043_9.group17.model.entity.BidTransaction;

import java.util.List;

/**
 * Hợp đồng truy vấn cho bảng {@code bid_transactions}.
 * <p>
 * Bid được insert vào bảng SAU KHI {@code Auction.placeBid()} đã xác thực hợp lệ.
 * DAO này không validate lại business rule — đó là việc của tầng service.
 * </p>
 */
public interface BidDAO {

    List<BidTransaction> findByAuctionId(String auctionId);

    boolean insert(String auctionId, BidTransaction bid);

    /** Đếm số bid của một phiên (dùng cho `BID_UPDATE` message). */
    int countByAuctionId(String auctionId);

    /** Đánh dấu các bid cũ thành OUTBID khi có bid mới cao hơn. */
    boolean markOutbid(String auctionId, double newWinningAmount);
}
