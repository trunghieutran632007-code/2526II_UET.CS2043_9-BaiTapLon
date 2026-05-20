package uet.cs2043_9.group17.server.socket;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.observer.Observer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cầu nối giữa pattern Observer của {@link Auction} và TCP socket layer.
 * <p>
 * Khi {@link Auction#notifyObservers()} được gọi (sau mỗi bid hợp lệ,
 * sau extend, sau close), {@link #update(Auction)} chạy. Vì callback chỉ
 * nhận {@link Auction} chứ không nói "có gì thay đổi", ta giữ một
 * {@link Snapshot} trạng thái lần cuối và diff để chọn đúng message type:
 * </p>
 * <ul>
 *   <li>Status đổi sang FINISHED/CANCELED → {@code AUCTION_CLOSED}.</li>
 *   <li>EndTime tăng (anti-sniping) → {@code TIME_EXTENDED}.</li>
 *   <li>Có bid mới (bidCount tăng) → {@code BID_UPDATE} + targeted {@code OUTBID_NOTICE} cho người cũ.</li>
 * </ul>
 * <p>
 * <b>Cách gắn:</b> sau khi {@link uet.cs2043_9.group17.server.dao.AuctionDAO}
 * load Auction từ DB, gọi {@code auction.addObserver(this)}. Để chỉ load mỗi
 * Auction 1 lần và giữ trong cache, dùng {@code AuctionRegistry} (M2 viết).
 * </p>
 */
public class SocketBroadcaster implements Observer {

    private final SocketServer server;
    private final Map<String, Snapshot> last = new ConcurrentHashMap<>();

    private record Snapshot(AuctionStatus status,
                            double currentPrice,
                            LocalDateTime endTime,
                            int bidCount,
                            String leaderUserId) { }

    /**
     * Tạo broadcaster trỏ tới {@link SocketServer} đã được khởi tạo.
     * <p>
     * Broadcaster sẽ gọi {@link SocketServer#broadcast} (toàn bộ subscriber)
     * hoặc {@link SocketServer#sendToUser} (chỉ user cụ thể) tuỳ loại sự kiện —
     * xem các nhánh trong {@link #update(Auction)}.
     * </p>
     *
     * @param server socket server cần đẩy message ra
     */
    public SocketBroadcaster(SocketServer server) {
        this.server = server;
    }

    @Override
    public void update(Auction a) {
        if (a == null || a.getAuctionId() == null) return;
        String aid = a.getAuctionId();

        Snapshot prev = last.get(aid);
        Bidder leader = a.getCurrentLeader();
        String leaderId   = leader != null ? leader.getId() : "NONE";
        String leaderName = leader != null ? leader.getUsername() : "NONE";

        Snapshot now = new Snapshot(
                a.getStatus(),
                a.getCurrentPrice(),
                a.getEndTime(),
                a.getBids() == null ? 0 : a.getBids().size(),
                leaderId
        );
        last.put(aid, now);

        // 1) Đóng phiên?
        if (now.status() == AuctionStatus.FINISHED || now.status() == AuctionStatus.CANCELED) {
            if (prev == null || prev.status() != now.status()) {
                boolean hasWinner = now.status() == AuctionStatus.FINISHED && leader != null;
                String winnerId   = hasWinner ? leaderId   : "NONE";
                String winnerName = hasWinner ? leaderName : "NONE";
                server.broadcast(aid, Protocol.encode(
                        Protocol.AUCTION_CLOSED,
                        aid,
                        now.status(),
                        winnerId,
                        winnerName,
                        (long) now.currentPrice()
                ));
            }
            return;
        }

        // 2) Anti-sniping đã gia hạn?
        if (prev != null && prev.endTime() != null && now.endTime() != null
                && now.endTime().isAfter(prev.endTime())) {
            server.broadcast(aid, Protocol.encode(
                    Protocol.TIME_EXTENDED,
                    aid,
                    now.endTime().toString()
            ));
        }

        // 3) Có bid mới?
        if (prev == null || now.bidCount() > prev.bidCount() || now.currentPrice() != prev.currentPrice()) {
            LocalDateTime bidTime = LocalDateTime.now();
            boolean autoBid = false;
            List<BidTransaction> bids = a.getBids();
            if (bids != null && !bids.isEmpty()) {
                BidTransaction latest = bids.get(bids.size() - 1);
                if (latest.getTimestamp() != null) {
                    bidTime = latest.getTimestamp();
                }
                autoBid = latest.isAutoBid();
            }

            server.broadcast(aid, Protocol.encode(
                    Protocol.BID_UPDATE,
                    aid,
                    (long) now.currentPrice(),
                    leaderId,
                    leaderName,
                    now.bidCount(),
                    bidTime.toString(),
                    autoBid ? "1" : "0"
            ));

            // 4) Người cũ vừa bị vượt? → OUTBID_NOTICE riêng
            if (prev != null && prev.leaderUserId() != null
                    && !"NONE".equals(prev.leaderUserId())
                    && !prev.leaderUserId().equals(now.leaderUserId())) {
                server.sendToUser(prev.leaderUserId(), Protocol.encode(
                        Protocol.OUTBID_NOTICE,
                        aid,
                        (long) now.currentPrice()
                ));
            }
        }
    }

    /** Reset snapshot khi reload Auction từ DB (tránh diff sai). */
    public void resetSnapshot(String auctionId) {
        last.remove(auctionId);
    }
}
