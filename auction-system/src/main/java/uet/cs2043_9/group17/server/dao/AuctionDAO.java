package uet.cs2043_9.group17.server.dao;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;

import java.util.List;
import java.util.Optional;

/**
 * Hợp đồng truy vấn cho bảng {@code auctions}.
 * <p>
 * Khi {@link #findById(String)} trả về một {@link Auction}, impl cần:
 * <ul>
 *   <li>Load luôn {@link Auction#getItem()} và {@link Auction#getSeller()} (JOIN).</li>
 *   <li>Load luôn {@link Auction#getBids()} (gọi {@link BidDAO#findByAuctionId(String)}).</li>
 *   <li>KHÔNG tự gắn Observer — việc đó do tầng `socket.SocketBroadcaster` tự gắn
 *       sau khi DAO trả về (xem `docs/protocol.md` §7).</li>
 * </ul>
 */
public interface AuctionDAO {

    Optional<Auction> findById(String auctionId);

    List<Auction> findAll();

    List<Auction> findByStatus(AuctionStatus status);

    List<Auction> findBySellerId(String sellerId);

    boolean insert(Auction auction);

    /**
     * Cập nhật giá hiện tại + người dẫn đầu + status. Gọi sau mỗi bid.
     * Chỉ ghi khi {@code currentPrice} không thấp hơn giá đang lưu — lượt ghi tới trễ
     * của một bid cũ hơn sẽ bị bỏ qua (trả {@code false}).
     */
    boolean updatePriceAndLeader(String auctionId, double currentPrice,
                                 String currentLeaderId, AuctionStatus status);

    /**
     * Cập nhật endTime khi anti-sniping gia hạn. Chỉ đẩy endTime về sau — giá trị
     * không mới hơn giá trị đang lưu sẽ bị bỏ qua (trả {@code false}).
     */
    boolean updateEndTime(String auctionId, java.time.LocalDateTime newEndTime);

    boolean updateStatus(String auctionId, AuctionStatus status);
}
