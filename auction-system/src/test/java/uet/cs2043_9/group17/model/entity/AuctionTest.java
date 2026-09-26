package uet.cs2043_9.group17.model.entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests cho {@link Auction}.
 * <p>
 * Bao phủ các case quan trọng nhất của business logic:
 * </p>
 * <ul>
 *   <li>Bid hợp lệ → cập nhật currentPrice + leader, sinh BidTransaction</li>
 *   <li>Bid quá thấp → từ chối, không thay đổi state</li>
 *   <li>Phiên chưa RUNNING → từ chối</li>
 *   <li>Phiên đã đóng → từ chối</li>
 *   <li>Anti-sniping: bid ở 30s cuối → endTime được gia hạn 30s</li>
 *   <li>Cờ {@code isAutoBid} trong overload {@code placeBid(b, amt, isAutoBid)}</li>
 * </ul>
 */
class AuctionTest {

    private Auction auction;
    private Bidder bidder1;
    private Bidder bidder2;

    @BeforeEach
    void setUp() {
        // Tạo phiên đã RUNNING: startTime trong quá khứ, endTime đủ xa
        LocalDateTime start = LocalDateTime.now().minusMinutes(1);
        LocalDateTime end   = LocalDateTime.now().plusMinutes(10);
        auction = new Auction("AUC-TEST-1", 1_000_000.0, 500_000.0, start, end);

        bidder1 = new Bidder("u1", LocalDateTime.now(), "alice", "alice@x.com", "pw", "BIDDER");
        bidder2 = new Bidder("u2", LocalDateTime.now(), "bob",   "bob@x.com",   "pw", "BIDDER");

        // Force chuyển sang RUNNING (scheduler có thể chưa kịp chạy)
        auction.start();
    }

    @Test
    @DisplayName("Bid hợp lệ: cập nhật currentPrice + leader + lưu BidTransaction")
    void placeBid_valid_updatesState() {
        boolean ok = auction.placeBid(bidder1, 1_500_000);
        assertTrue(ok, "Bid hợp lệ phải trả về true");
        assertEquals(1_500_000, auction.getCurrentPrice(), 0.0001);
        assertSame(bidder1, auction.getCurrentLeader());
        assertEquals(1, auction.getBids().size());
        assertEquals(1_500_000, auction.getBids().get(0).getAmount(), 0.0001);
        assertFalse(auction.getBids().get(0).isAutoBid());
    }

    @Test
    @DisplayName("Bid thấp hơn currentPrice: từ chối, state không đổi")
    void placeBid_lowerThanCurrent_rejected() {
        auction.placeBid(bidder1, 2_000_000);
        boolean ok = auction.placeBid(bidder2, 1_800_000); // thấp hơn
        assertFalse(ok);
        assertEquals(2_000_000, auction.getCurrentPrice(), 0.0001);
        assertSame(bidder1, auction.getCurrentLeader());
        assertEquals(1, auction.getBids().size());
    }

    @Test
    @DisplayName("Bid bằng currentPrice: từ chối (phải LỚN HƠN)")
    void placeBid_equalsCurrent_rejected() {
        auction.placeBid(bidder1, 1_500_000);
        boolean ok = auction.placeBid(bidder2, 1_500_000);
        assertFalse(ok);
    }

    @Test
    @DisplayName("Phiên CANCELED: không nhận bid mới")
    void placeBid_canceledAuction_rejected() {
        auction.setStatus(AuctionStatus.CANCELED);
        boolean ok = auction.placeBid(bidder1, 5_000_000);
        assertFalse(ok);
        assertEquals(1_000_000, auction.getCurrentPrice(), 0.0001);
    }

    @Test
    @DisplayName("Phiên FINISHED: không nhận bid mới")
    void placeBid_finishedAuction_rejected() {
        auction.setStatus(AuctionStatus.FINISHED);
        boolean ok = auction.placeBid(bidder1, 5_000_000);
        assertFalse(ok);
    }

    @Test
    @DisplayName("Anti-sniping: bid khi còn <30s thì endTime được đẩy thêm 30s")
    void placeBid_antiSniping_extendsEndTime() {
        // Tạo phiên riêng có endTime chỉ còn 10s
        LocalDateTime soon = LocalDateTime.now().plusSeconds(10);
        Auction a = new Auction("AUC-SNIPE", 1_000_000, 500_000,
                LocalDateTime.now().minusMinutes(1), soon);
        a.start();

        LocalDateTime endBefore = a.getEndTime();
        boolean ok = a.placeBid(bidder1, 1_500_000);

        assertTrue(ok);
        // endTime phải lùi thêm ít nhất 25s so với endTime cũ (chấp nhận sai số 5s
        // do thời gian chạy test)
        long diff = java.time.Duration.between(endBefore, a.getEndTime()).getSeconds();
        assertTrue(diff >= 25 && diff <= 35,
                "Expected anti-sniping kéo dài ~30s, got " + diff + "s");
    }

    @Test
    @DisplayName("Overload placeBid(b, amt, true): BidTransaction có isAutoBid=true")
    void placeBid_autoBidFlag_setOnBidTransaction() {
        boolean ok = auction.placeBid(bidder1, 1_500_000, true);
        assertTrue(ok);
        assertTrue(auction.getBids().get(0).isAutoBid(),
                "Bid tạo qua overload phải có isAutoBid=true");
    }

    @Test
    @DisplayName("getWinner() trả null khi phiên chưa kết thúc")
    void getWinner_returnsNull_whenStillRunning() {
        auction.placeBid(bidder1, 2_000_000);
        assertNull(auction.getWinner());
    }

    @Test
    @DisplayName("Hai bid liên tiếp: leader đổi theo người trả cao hơn")
    void placeBid_twoBidders_leaderSwaps() {
        auction.placeBid(bidder1, 1_500_000);
        assertSame(bidder1, auction.getCurrentLeader());

        auction.placeBid(bidder2, 2_000_000);
        assertSame(bidder2, auction.getCurrentLeader());
        assertEquals(2, auction.getBids().size());
        assertEquals(2_000_000, auction.getCurrentPrice(), 0.0001);
    }

    @Test
    @DisplayName("tryPlaceBid trả về đúng BidTransaction vừa tạo; bị từ chối thì rỗng")
    void tryPlaceBid_returnsCreatedTransaction() {
        var placed = auction.tryPlaceBid(bidder1, 1_500_000, false);

        assertTrue(placed.isPresent());
        assertSame(bidder1, placed.get().getBidder());
        assertEquals(1_500_000, placed.get().getAmount(), 0.0001);
        assertSame(placed.get(), auction.getBids().get(0));
        assertTrue(auction.tryPlaceBid(bidder2, 1_200_000, false).isEmpty());
    }

    @Test
    @DisplayName("NaN/Infinity bị từ chối và không làm hỏng phiên")
    void placeBid_nonFiniteAmount_rejected() {
        // Lỗi cũ: Infinity được nhận rồi "khoá" phiên; NaN được nhận rồi mọi bid sau
        // đó — kể cả thấp hơn giá khởi điểm — đều hợp lệ.
        assertFalse(auction.placeBid(bidder1, Double.POSITIVE_INFINITY));
        assertFalse(auction.placeBid(bidder1, Double.NaN));
        assertEquals(1_000_000, auction.getCurrentPrice(), 0.0001);

        assertFalse(auction.placeBid(bidder2, 1));
        assertTrue(auction.placeBid(bidder2, 1_500_000));
    }
}
