package uet.cs2043_9.group17.model.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests cho {@link AutoBidConfig}.
 * <ul>
 *   <li>compareTo theo registeredAt (ai đăng ký trước được ưu tiên)</li>
 *   <li>PriorityQueue trả về theo thứ tự đúng</li>
 *   <li>Constructor mở rộng giữ nguyên registeredAt (cho DAO)</li>
 * </ul>
 */
class AutoBidConfigTest {

    private Bidder mkBidder(String id, String name) {
        return new Bidder(id, LocalDateTime.now(), name, name + "@x.com", "pw", "BIDDER");
    }

    @Test
    @DisplayName("compareTo: cfg đăng ký TRƯỚC có thứ tự nhỏ hơn (ưu tiên cao hơn trong PriorityQueue)")
    void compareTo_earlierIsSmaller() {
        AutoBidConfig early = new AutoBidConfig(mkBidder("u1", "alice"), 5_000_000, 100_000,
                LocalDateTime.of(2026, 5, 14, 10, 0, 0));
        AutoBidConfig late = new AutoBidConfig(mkBidder("u2", "bob"), 5_000_000, 100_000,
                LocalDateTime.of(2026, 5, 14, 11, 0, 0));

        assertTrue(early.compareTo(late) < 0, "early phải có thứ tự < late");
        assertTrue(late.compareTo(early) > 0);
        assertEquals(0, early.compareTo(early));
    }

    @Test
    @DisplayName("PriorityQueue<AutoBidConfig>: poll() trả về config đăng ký sớm nhất")
    void priorityQueue_returnsEarliestFirst() {
        AutoBidConfig c1 = new AutoBidConfig(mkBidder("u1", "alice"), 5_000_000, 100_000,
                LocalDateTime.of(2026, 5, 14, 12, 0, 0));
        AutoBidConfig c2 = new AutoBidConfig(mkBidder("u2", "bob"), 5_000_000, 100_000,
                LocalDateTime.of(2026, 5, 14, 10, 0, 0));
        AutoBidConfig c3 = new AutoBidConfig(mkBidder("u3", "charlie"), 5_000_000, 100_000,
                LocalDateTime.of(2026, 5, 14, 11, 0, 0));

        PriorityQueue<AutoBidConfig> queue = new PriorityQueue<>(List.of(c1, c2, c3));
        assertSame(c2, queue.poll(), "c2 (10:00) phải ra trước");
        assertSame(c3, queue.poll(), "c3 (11:00) tiếp theo");
        assertSame(c1, queue.poll(), "c1 (12:00) cuối");
    }

    @Test
    @DisplayName("Collections.sort: sắp xếp đúng theo registeredAt")
    void collectionsSort_byRegisteredAt() {
        AutoBidConfig c1 = new AutoBidConfig(mkBidder("u1", "alice"), 5_000_000, 100_000,
                LocalDateTime.of(2026, 5, 14, 15, 0, 0));
        AutoBidConfig c2 = new AutoBidConfig(mkBidder("u2", "bob"), 5_000_000, 100_000,
                LocalDateTime.of(2026, 5, 14, 10, 0, 0));
        List<AutoBidConfig> list = new ArrayList<>(List.of(c1, c2));
        Collections.sort(list);
        assertSame(c2, list.get(0));
        assertSame(c1, list.get(1));
    }

    @Test
    @DisplayName("Constructor mở rộng: giữ registeredAt truyền vào, không override = now()")
    void extendedConstructor_preservesRegisteredAt() {
        LocalDateTime stamp = LocalDateTime.of(2025, 1, 1, 0, 0);
        AutoBidConfig cfg = new AutoBidConfig(mkBidder("u1", "alice"),
                5_000_000, 100_000, stamp);
        assertEquals(stamp, cfg.getRegisteredAt());
    }

    @Test
    @DisplayName("Getters: maxBid + increment + bidder đúng giá trị đã set")
    void getters_returnValuesFromConstructor() {
        Bidder b = mkBidder("u1", "alice");
        AutoBidConfig cfg = new AutoBidConfig(b, 5_000_000, 200_000);
        assertEquals(5_000_000, cfg.getMaxBid(), 0.0001);
        assertEquals(200_000, cfg.getIncrement(), 0.0001);
        assertSame(b, cfg.getBidder());
        assertNotNull(cfg.getRegisteredAt());
    }
}
