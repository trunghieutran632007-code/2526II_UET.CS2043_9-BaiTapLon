package uet.cs2043_9.group17.server.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AutoBidConfig;
import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.server.dao.AutoBidConfigDAO;
import uet.cs2043_9.group17.server.dao.BidDAO;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test cho {@link AutoBidManager} — chạy engine thật (executor riêng) trên một
 * {@link Auction} thật, với DAO giả lập trong bộ nhớ.
 * <p>
 * Lịch sử bid được so sánh dạng {@code "carol=150 bob=800* alice=810*"}
 * ({@code *} = bid do auto-bid đặt). Các chú thích "Lỗi cũ" ghi lại kết quả của
 * phiên bản trước khi sửa, đo bằng chính kịch bản đó.
 * </p>
 */
class AutoBidManagerTest {

    private final Bidder alice = bidder("alice");
    private final Bidder bob   = bidder("bob");
    private final Bidder carol = bidder("carol");
    private final Bidder dave  = bidder("dave");

    private InMemoryConfigDAO configs;
    private RecordingBidDAO bidDAO;
    private FakeAuctionDAO auctionDAO;
    private AutoBidManager engine;
    private Auction auction;

    @BeforeEach
    void setUp() {
        configs = new InMemoryConfigDAO();
        bidDAO = new RecordingBidDAO();
        auctionDAO = new FakeAuctionDAO();
        engine = new AutoBidManager(configs, auctionDAO, bidDAO);

        // Phiên đang RUNNING, giá khởi điểm 100, còn 10 phút (không dính anti-sniping)
        auction = new Auction("AUC-AUTO", 100, 100,
                LocalDateTime.now().minusMinutes(1), LocalDateTime.now().plusMinutes(10));
        auction.start();
        auction.addObserver(engine);
    }

    @AfterEach
    void tearDown() {
        engine.shutdown();
    }

    @Test
    @DisplayName("Bid thủ công kích hoạt đủ vòng proxy: maxBid cao nhất thắng ở giá maxBid cao nhì + bước giá")
    void manualBid_resolvesAllProxies() throws Exception {
        configs.add(auction, cfg(alice, 1000, 10, 2));
        configs.add(auction, cfg(bob, 800, 10, 1));

        auction.placeBid(carol, 150);
        settle();

        // Lỗi cũ: "carol=150 alice=160*" rồi dừng — bob (max 800) không bao giờ phản ứng
        assertEquals("carol=150 bob=800* alice=810*", history());
        assertSame(alice, auction.getCurrentLeader());
    }

    @Test
    @DisplayName("Người có auto-bid cao nhất vẫn thắng dù chính họ vừa bid tay")
    void autoBidderWhoBidsManually_stillWins() throws Exception {
        configs.add(auction, cfg(alice, 1000, 10, 2));
        configs.add(auction, cfg(bob, 800, 10, 1));

        auction.placeBid(alice, 150);
        settle();

        // Lỗi cũ: "alice=150 bob=160*" → bob THẮNG với 160 dù alice sẵn sàng trả tới 1000
        assertEquals("alice=150 bob=800* alice=810*", history());
        assertSame(alice, auction.getCurrentLeader());
    }

    @Test
    @DisplayName("3 cấu hình: maxBid cao nhì quyết định giá, người thấp nhất không cần xuất hiện")
    void threeProxies_secondHighestSetsThePrice() throws Exception {
        configs.add(auction, cfg(alice, 1000, 10, 3));
        configs.add(auction, cfg(bob, 800, 10, 2));
        configs.add(auction, cfg(dave, 900, 10, 1));

        auction.placeBid(carol, 150);
        settle();

        assertEquals("carol=150 dave=900* alice=910*", history());
    }

    @Test
    @DisplayName("Hoà maxBid: người đăng ký trước giữ phiên ở đúng mức maxBid")
    void equalMaxBid_earlierRegistrationWins() throws Exception {
        configs.add(auction, cfg(alice, 800, 10, 2));   // đăng ký trước
        configs.add(auction, cfg(bob, 800, 10, 1));

        auction.placeBid(carol, 150);
        settle();

        assertEquals("carol=150 alice=800*", history());
    }

    @Test
    @DisplayName("Lưu cấu hình có hiệu lực ngay, không phải chờ người khác bid tiếp")
    void savingConfig_takesEffectImmediately() throws Exception {
        auction.placeBid(carol, 150);
        settle();

        assertTrue(engine.saveConfig(auction, cfg(alice, 1000, 10, 0)));
        settle();

        // Lỗi cũ: không có gì xảy ra cho tới khi có bid mới
        assertEquals("carol=150 alice=160*", history());
    }

    @Test
    @DisplayName("Người dẫn đầu không có đối thủ thì không tự nâng giá")
    void leaderWithoutChallenger_doesNotBidAgainstItself() throws Exception {
        engine.saveConfig(auction, cfg(alice, 1000, 10, 0));
        settle();
        auction.notifyObservers();   // thêm một trigger bất kỳ
        settle();

        assertEquals("alice=110*", history());
    }

    @Test
    @DisplayName("Ghi xuống DB đúng các bid engine đã đặt, theo thứ tự, leader khớp với giá")
    void persistsPlacedBids_withMatchingLeader() throws Exception {
        configs.add(auction, cfg(alice, 1000, 10, 2));
        configs.add(auction, cfg(bob, 800, 10, 1));

        auction.placeBid(carol, 150);   // bid thủ công do BidApi lưu — engine không lưu lại
        settle();

        assertEquals(List.of("bob=800*", "alice=810*"), bidDAO.inserted);
        FakeAuctionDAO.PriceWrite last = auctionDAO.priceWrites.get(auctionDAO.priceWrites.size() - 1);
        assertEquals(810, last.price(), 0.001);
        assertEquals(alice.getId(), last.leaderId());
    }

    @Test
    @DisplayName("Cấu hình có NaN/Infinity bị bỏ qua, giá phiên không bị hỏng")
    void nonFiniteConfigs_areIgnored() throws Exception {
        configs.add(auction, cfg(alice, 1000, Double.NaN, 2));
        configs.add(auction, cfg(bob, Double.POSITIVE_INFINITY, 10, 1));

        auction.placeBid(carol, 150);
        settle();

        assertEquals("carol=150", history());
        assertEquals(150, auction.getCurrentPrice(), 0.001);
    }

    // ===== helpers =====

    private void settle() throws InterruptedException {
        assertTrue(engine.awaitIdle(5_000), "Engine auto-bid chưa xử lý xong sau 5 giây");
    }

    private String history() {
        return auction.getBids().stream().map(AutoBidManagerTest::label).collect(Collectors.joining(" "));
    }

    private static String label(BidTransaction t) {
        return t.getBidder().getUsername() + "=" + (long) t.getAmount() + (t.isAutoBid() ? "*" : "");
    }

    private static Bidder bidder(String name) {
        return new Bidder(name, LocalDateTime.now(), name, name + "@x.com", "pw", "BIDDER");
    }

    /** Cấu hình đăng ký cách đây {@code secondsAgo} giây (số lớn hơn = đăng ký sớm hơn). */
    private static AutoBidConfig cfg(Bidder b, double maxBid, double increment, int secondsAgo) {
        return new AutoBidConfig(b, maxBid, increment, LocalDateTime.now().minusSeconds(secondsAgo));
    }

    /** {@link AutoBidConfigDAO} trong bộ nhớ, UPSERT theo bidder giống bản JDBC. */
    static final class InMemoryConfigDAO implements AutoBidConfigDAO {
        private final Map<String, List<AutoBidConfig>> byAuction = new ConcurrentHashMap<>();

        /** Ghi thẳng vào "DB" — như cấu hình đã được lưu từ trước. */
        void add(Auction a, AutoBidConfig c) {
            upsert(a.getAuctionId(), c);
        }

        @Override
        public List<AutoBidConfig> findByAuctionId(String auctionId) {
            return new ArrayList<>(byAuction.getOrDefault(auctionId, List.of()));
        }

        @Override
        public Optional<AutoBidConfig> find(String auctionId, String bidderId) {
            return findByAuctionId(auctionId).stream()
                    .filter(c -> c.getBidder().getId().equals(bidderId))
                    .findFirst();
        }

        @Override
        public boolean upsert(String auctionId, AutoBidConfig config) {
            byAuction.compute(auctionId, (k, list) -> {
                List<AutoBidConfig> out = list == null ? new ArrayList<>() : new ArrayList<>(list);
                out.removeIf(c -> c.getBidder().getId().equals(config.getBidder().getId()));
                out.add(config);
                return out;
            });
            return true;
        }

        @Override
        public boolean delete(String auctionId, String bidderId) {
            List<AutoBidConfig> list = byAuction.get(auctionId);
            return list != null && list.removeIf(c -> c.getBidder().getId().equals(bidderId));
        }
    }

    /** {@link BidDAO} chỉ ghi lại các bid được insert, dạng {@code "user=amount*"}. */
    static final class RecordingBidDAO implements BidDAO {
        final List<String> inserted = new CopyOnWriteArrayList<>();

        @Override
        public List<BidTransaction> findByAuctionId(String auctionId) {
            return List.of();
        }

        @Override
        public boolean insert(String auctionId, BidTransaction bid) {
            inserted.add(label(bid));
            return true;
        }

        @Override
        public int countByAuctionId(String auctionId) {
            return inserted.size();
        }

        @Override
        public boolean markOutbid(String auctionId, double newWinningAmount) {
            return true;
        }
    }
}
