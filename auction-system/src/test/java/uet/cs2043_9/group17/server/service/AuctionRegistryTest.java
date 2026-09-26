package uet.cs2043_9.group17.server.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.Bidder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;
import static uet.cs2043_9.group17.model.entity.AuctionStatus.CANCELED;
import static uet.cs2043_9.group17.model.entity.AuctionStatus.FINISHED;
import static uet.cs2043_9.group17.model.entity.AuctionStatus.OPEN;
import static uet.cs2043_9.group17.model.entity.AuctionStatus.RUNNING;

/**
 * Test cho việc ghi trạng thái phiên xuống DB ({@link AuctionStatusPersister}) và nạp
 * lại phiên từ DB ({@link AuctionRegistry}), với {@link FakeAuctionDAO} dựng Auction
 * theo đúng các bước của {@code AuctionDAOJdbc.mapAuction}.
 */
class AuctionRegistryTest {

    private final Bidder winner = new Bidder("u-win", LocalDateTime.now(), "winner",
            "winner@x.com", "pw", "BIDDER");

    private FakeAuctionDAO dao;
    private AuctionRegistry registry;

    @BeforeEach
    void setUp() {
        dao = new FakeAuctionDAO();
        registry = new AuctionRegistry(dao, new AuctionStatusPersister(dao));
    }

    @Test
    @DisplayName("Phiên tự đóng khi hết giờ: trạng thái FINISHED được ghi xuống DB")
    void scheduledClose_isPersisted() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        Auction a = new Auction("AUC-TIMER", 100, 100, now.minusMinutes(1), now.plusMinutes(10));
        registry.register(a);                      // như POST /auctions
        assertTrue(a.placeBid(winner, 500));       // còn 10 phút → không dính anti-sniping

        // Rút ngắn giờ kết thúc rồi để scheduler của Auction tự đóng phiên (không gọi close())
        a.setEndTime(LocalDateTime.now().plus(Duration.ofMillis(300)));
        waitUntil(() -> dao.statusWrites.contains("AUC-TIMER=FINISHED"), 5_000);

        // Lỗi cũ: chỉ RAM đổi sang FINISHED, DB không có lượt ghi trạng thái nào
        assertEquals(FINISHED, a.getStatus());
    }

    @Test
    @DisplayName("Chỉ ghi DB khi trạng thái thực sự đổi, không ghi lại sau mỗi bid")
    void persister_writesOnlyOnStatusChange() {
        LocalDateTime now = LocalDateTime.now();
        Auction a = new Auction("AUC-QUIET", 100, 100, now.minusMinutes(1), now.plusMinutes(10));
        registry.register(a);

        a.placeBid(winner, 200);
        a.placeBid(winner, 300);
        a.placeBid(winner, 400);
        a.close();

        assertEquals(List.of("AUC-QUIET=RUNNING", "AUC-QUIET=FINISHED"), dao.statusWrites);
    }

    @Test
    @DisplayName("Sau restart: phiên đã hết giờ mà DB còn ghi RUNNING được đóng đúng người thắng")
    void get_expiredRunningAuction_isClosedAndPersisted() {
        LocalDateTime now = LocalDateTime.now();
        dao.putRow("AUC-OLD", RUNNING, now.minusHours(2), now.minusHours(1), 500, winner);

        Auction a = registry.get("AUC-OLD").orElseThrow();

        // Lỗi cũ: vẫn RUNNING, getWinner() == null và không bao giờ được đóng lại
        assertEquals(FINISHED, a.getStatus());
        assertSame(winner, a.getWinner());
        assertEquals(FINISHED, dao.dbStatus("AUC-OLD"));
    }

    @Test
    @DisplayName("Khởi động: nạp mọi phiên OPEN/RUNNING, đóng phiên quá giờ và ghi bù trạng thái")
    void loadActive_recoversActiveAuctions() {
        LocalDateTime now = LocalDateTime.now();
        dao.putRow("ENDED-WITH-BIDS", RUNNING, now.minusHours(2), now.minusHours(1), 500, winner);
        dao.putRow("ENDED-NO-BIDS", OPEN, now.minusHours(2), now.minusHours(1), 100, null);
        dao.putRow("STARTED", OPEN, now.minusMinutes(5), now.plusHours(1), 100, null);
        dao.putRow("UPCOMING", OPEN, now.plusHours(1), now.plusHours(2), 100, null);
        dao.putRow("DONE", FINISHED, now.minusDays(1), now.minusHours(20), 700, winner);

        assertEquals(4, registry.loadActive());

        assertEquals(FINISHED, dao.dbStatus("ENDED-WITH-BIDS"));
        assertEquals(CANCELED, dao.dbStatus("ENDED-NO-BIDS"));
        assertEquals(RUNNING, dao.dbStatus("STARTED"));
        assertEquals(OPEN, dao.dbStatus("UPCOMING"));
        assertEquals(4, registry.size(), "Phiên đã FINISHED không cần nạp");

        // Phiên nạp lúc khởi động đã có observer: lần đóng sau (vd do scheduler) được ghi DB
        registry.get("STARTED").orElseThrow().close();
        assertEquals(CANCELED, dao.dbStatus("STARTED"));
    }

    @Test
    @DisplayName("Nhiều request cùng lúc chỉ load và gắn observer cho đúng một instance")
    void concurrentGet_loadsOnlyOnce() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        dao.putRow("AUC-HOT", RUNNING, now.minusMinutes(5), now.plusHours(1), 200, winner);
        dao.loadDelayMillis = 50;   // giả lập truy vấn DB chậm để các request chồng lên nhau

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Auction>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                go.await();
                return registry.get("AUC-HOT").orElseThrow();
            }));
        }
        go.countDown();
        Set<Auction> distinct = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Future<Auction> f : results) distinct.add(f.get());
        pool.shutdown();

        // Lỗi cũ: mỗi request tự load một bản; các bản bị loại vẫn mang observer
        assertEquals(1, distinct.size());
        assertEquals(1, dao.loads.get());
    }

    private static void waitUntil(BooleanSupplier condition, long timeoutMillis) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "Hết thời gian chờ điều kiện");
            Thread.sleep(20);
        }
    }
}
