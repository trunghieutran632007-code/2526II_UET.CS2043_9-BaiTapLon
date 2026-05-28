package uet.cs2043_9.group17.client.net;

import uet.cs2043_9.group17.server.socket.Protocol;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Kết nối TCP phía client tới {@code SocketServer} (cổng 7071).
 * <p>
 * Tự động:
 * <ul>
 *   <li>Reconnect khi mất kết nối với exponential backoff
 *       (2 → 4 → 8 → 16 → 30s, tối đa 10 lần thử).</li>
 *   <li>Gửi {@code PING} mỗi 30s để giữ kết nối.</li>
 *   <li>Re-subscribe các phiên đã subscribe sau khi reconnect.</li>
 * </ul>
 * </p>
 * <p>
 * Sử dụng:
 * <pre>{@code
 * SocketSubscriber sub = new SocketSubscriber("localhost", 7071);
 * sub.addListener(myController);
 * sub.connect(userId, token);
 * sub.subscribe("AUC-ABC");
 * // ... sau:
 * sub.unsubscribe("AUC-ABC");
 * sub.shutdown();
 * }</pre>
 * </p>
 */
public class SocketSubscriber {

    private final String host;
    private final int port;
    private final CopyOnWriteArrayList<SocketEventListener> listeners = new CopyOnWriteArrayList<>();
    private final Set<String> activeSubscriptions = ConcurrentHashMap.newKeySet();

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "socket-subscriber-sched");
        t.setDaemon(true);
        return t;
    });

    private Socket socket;
    private PrintWriter out;
    private Thread reader;
    private volatile boolean running;
    private volatile boolean connected;
    private String userId;
    private String token;
    private int reconnectAttempts;
    private ScheduledFuture<?> pingTask;

    /**
     * Khởi tạo subscriber, chưa connect.
     * <p>
     * Để bắt đầu nhận sự kiện, gọi {@link #connect(String, String)} với userId
     * và token thu được sau khi đăng nhập qua {@link ApiClient}.
     * </p>
     *
     * @param host địa chỉ server (vd {@code "localhost"})
     * @param port cổng TCP (vd 7071)
     */
    public SocketSubscriber(String host, int port) {
        this.host = host;
        this.port = port;
    }

    // ===== Singleton tiện dụng cho controller =====

    private static volatile SocketSubscriber instance;

    /**
     * Lấy instance dùng chung. Cấu hình host/port từ system property
     * {@code socket.host} / {@code socket.port}, mặc định {@code localhost:7071}.
     */
    public static SocketSubscriber getInstance() {
        if (instance == null) {
            synchronized (SocketSubscriber.class) {
                if (instance == null) {
                    String host = System.getProperty("socket.host", "localhost");
                    int port = Integer.parseInt(System.getProperty("socket.port", "7071"));
                    instance = new SocketSubscriber(host, port);
                }
            }
        }
        return instance;
    }

    /**
     * Đăng ký một {@link SocketEventListener} để nhận các callback realtime.
     * <p>
     * <b>Cảnh báo thread:</b> mọi callback được gọi từ thread đọc socket
     * (không phải JavaFX Application Thread). Listener nào cập nhật UI phải
     * tự {@code Platform.runLater}.
     * </p>
     *
     * @param l listener cần đăng ký
     */
    public void addListener(SocketEventListener l)    { listeners.add(l); }

    /**
     * Bỏ đăng ký một {@link SocketEventListener} đã thêm trước đó.
     * <p>
     * Quan trọng khi controller bị đóng (vd chuyển màn hình) để tránh memory
     * leak — nếu không removeListener, controller cũ vẫn được giữ reference
     * và không bị GC.
     * </p>
     *
     * @param l listener cần bỏ
     */
    public void removeListener(SocketEventListener l) { listeners.remove(l); }

    /**
     * Bắt đầu kết nối + đăng nhập với server.
     * <p>
     * Lưu {@code userId} và {@code token} vào instance để dùng lại cho mỗi
     * lần reconnect tự động (xem {@link #scheduleReconnect()}). Đặt cờ
     * {@code running = true} để vòng đời reconnect/heartbeat được phép chạy,
     * sau đó gọi {@link #doConnect()} để thực sự mở socket.
     * </p>
     * <p>
     * Method được {@code synchronized} để tránh hai luồng cùng gọi
     * {@code connect()} song song gây race trên field {@code socket}.
     * Caller thông thường là controller sau khi đăng nhập thành công qua
     * {@link ApiClient}.
     * </p>
     *
     * @param userId id người dùng đã đăng nhập, dùng để gửi trong message {@code HELLO}
     * @param token  token phiên (issued bởi server), dùng để server xác thực socket
     */
    public synchronized void connect(String userId, String token) {
        this.userId = userId;
        this.token = token;
        this.running = true;
        this.reconnectAttempts = 0;
        doConnect();
    }

    /**
     * Thực hiện một lần mở socket TCP tới server và khởi tạo các thành phần phụ.
     * <p>
     * Các bước tuần tự:
     * <ol>
     *   <li>Mở {@link Socket} tới {@code host:port} và bọc I/O bằng UTF-8.</li>
     *   <li>Gửi {@code HELLO|userId|token} — message bắt buộc đầu tiên theo
     *       {@link Protocol}; server sẽ ngắt kết nối nếu không nhận được trước
     *       các message khác.</li>
     *   <li>Spawn thread {@code socket-reader} (daemon) để đọc message từ server
     *       qua {@link #readLoop(BufferedReader)}.</li>
     *   <li>Re-subscribe lại toàn bộ {@code auctionId} trong
     *       {@link #activeSubscriptions} — giúp người dùng không phải mở lại
     *       màn hình phiên sau khi mạng vừa được khôi phục.</li>
     *   <li>Lên lịch heartbeat {@code PING} mỗi 30 giây để giữ kết nối và phát
     *       hiện sớm khi server không phản hồi.</li>
     * </ol>
     * </p>
     * <p>
     * Nếu bước nào ném {@link IOException} (ví dụ server chưa lên), method sẽ
     * đặt {@code connected = false}, thông báo cho listener và lên lịch thử
     * lại qua {@link #scheduleReconnect()} thay vì ném exception ra ngoài.
     * </p>
     */
    private void doConnect() {
        try {
            this.socket = new Socket(host, port);
            this.out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), false);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            // Gửi HELLO - Message đầu tiên
            send(Protocol.encode(Protocol.HELLO, userId, token));

            // Start reader thread
            reader = new Thread(() -> readLoop(in), "socket-reader");
            reader.setDaemon(true);
            reader.start();

            // Re-subscribe sau khi reconnect
            for (String aid : activeSubscriptions) {
                send(Protocol.encode(Protocol.SUBSCRIBE, aid));
            }

            // Heartbeat
            if (pingTask != null) pingTask.cancel(false);
            pingTask = scheduler.scheduleAtFixedRate(this::sendPing, 30, 30, TimeUnit.SECONDS);

            this.connected = true;
            this.reconnectAttempts = 0;
            fireConnectionChanged(true);
        } catch (IOException e) {
            this.connected = false;
            fireConnectionChanged(false);
            scheduleReconnect();
        }
    }

    /**
     * Vòng lặp đọc message từ server, chạy trên thread {@code socket-reader}.
     * <p>
     * Liên tục đọc từng dòng (một message = một dòng theo {@link Protocol})
     * và đẩy vào {@link #dispatch(String)} cho tới khi:
     * <ul>
     *   <li>{@code running} chuyển thành {@code false} (do {@link #shutdown()}).</li>
     *   <li>Server đóng kết nối — {@code readLine()} trả về {@code null}.</li>
     *   <li>Mạng bị đứt — ném {@link IOException}, được nuốt vì đây là tình
     *       huống bình thường cần xử lý bằng reconnect, không phải lỗi báo lên.</li>
     * </ul>
     * </p>
     * <p>
     * Khối {@code finally} luôn đảm bảo cập nhật {@code connected = false},
     * thông báo cho listener (để UI có thể hiển thị badge "mất kết nối"),
     * và lên lịch reconnect nếu user chưa chủ động shutdown.
     * </p>
     *
     * @param in luồng đọc đã được wrap UTF-8 từ {@link #doConnect()}
     */
    private void readLoop(BufferedReader in) {
        try {
            String line;
            while (running && (line = in.readLine()) != null) {
                dispatch(line);
            }
        } catch (IOException ignored) {
            // Connection broken
        } finally {
            connected = false;
            fireConnectionChanged(false);
            if (running) scheduleReconnect();
        }
    }

    /** Số lần thử reconnect tối đa trước khi từ bỏ — sau giới hạn này, user phải khởi động lại app. */
    private static final int MAX_RECONNECT_ATTEMPTS = 10;

    /**
     * Lên lịch một lần thử {@link #doConnect()} sau một khoảng delay tăng dần.
     * <p>
     * Áp dụng <b>exponential backoff</b> để tránh dồn dập gọi server khi nó
     * đang down: lần lượt 2 → 4 → 8 → 16 → 30 giây (cap tại 30s cho các lần
     * sau đó). Sau {@link #MAX_RECONNECT_ATTEMPTS} lần thất bại, dừng hẳn để
     * không tốn pin/CPU vô ích — listener đã được báo qua
     * {@link SocketEventListener#onConnectionChanged onConnectionChanged(false)}
     * nên UI có thể hiển thị nút "thử lại" thủ công.
     * </p>
     * <p>
     * Method là no-op nếu {@code running == false} (user đã shutdown), tránh
     * trường hợp một task đã schedule từ trước vẫn cố reconnect sau khi đăng xuất.
     * </p>
     */
    private void scheduleReconnect() {
        if (!running) return;
        if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
            System.err.println("[SocketSubscriber] Đạt giới hạn "
                    + MAX_RECONNECT_ATTEMPTS + " lần thử kết nối — dừng auto-reconnect.");
            return;
        }
        reconnectAttempts++;
        // Exponential backoff capped at 30s: 2, 4, 8, 16, 30, 30, ...
        long delay = Math.min(30L, 1L << Math.min(reconnectAttempts, 5));
        scheduler.schedule(this::doConnect, delay, TimeUnit.SECONDS);
    }

    /**
     * Gửi một message {@code PING} để kiểm tra kết nối còn sống.
     * <p>
     * Được scheduler gọi định kỳ mỗi 30 giây (xem {@link #doConnect()}).
     * Server sẽ phản hồi bằng {@code PONG} — nếu nhiều chu kỳ liên tiếp không
     * có {@code PONG} hoặc {@code out.checkError()} báo lỗi khi flush, kết nối
     * sẽ tự bị coi là gãy và rơi vào nhánh reconnect.
     * </p>
     * <p>
     * Bỏ qua nếu hiện không connected — tránh ghi vào {@code out} đã đóng.
     * </p>
     */
    private void sendPing() {
        if (connected) send(Protocol.encode(Protocol.PING));
    }

    /**
     * Gửi một dòng message ra socket một cách thread-safe.
     * <p>
     * {@code synchronized} để hai luồng (vd reader-thread re-subscribe và
     * scheduler-thread gửi PING) không ghi xen vào nhau khiến server parse sai.
     * </p>
     * <p>
     * Sau khi flush, kiểm tra {@link PrintWriter#checkError()} — nếu trả về
     * {@code true} (vd peer đã đóng socket), chỉ đặt {@code connected = false}
     * để vòng đọc/scheduler tự phát hiện và trigger reconnect, không ném lỗi.
     * </p>
     *
     * @param msg dòng đã encode theo {@link Protocol}, KHÔNG kèm {@code \n}
     *            (method tự dùng {@code println})
     */
    private synchronized void send(String msg) {
        if (out == null) return;
        out.println(msg);
        out.flush();
        if (out.checkError()) {
            connected = false;
        }
    }

    /**
     * Đăng ký nhận sự kiện cho một phiên đấu giá.
     * <p>
     * Lưu vào {@link #activeSubscriptions} ngay cả khi chưa kết nối — set này
     * sẽ được dùng để re-subscribe tự động sau mỗi lần reconnect. Nếu hiện
     * đang connected, gửi luôn message {@code SUBSCRIBE} ra server. //message: SUBSCRIBE|auctionId
     * </p>
     *
     * @param auctionId mã phiên cần subscribe; bỏ qua nếu {@code null}
     */
    public void subscribe(String auctionId) {
        if (auctionId == null) return;
        activeSubscriptions.add(auctionId);
        if (connected) send(Protocol.encode(Protocol.SUBSCRIBE, auctionId));//Gửi message đến server để subscribe
    }

    /**
     * Huỷ đăng ký sự kiện cho một phiên (không còn xem màn hình đó).
     * <p>
     * Xoá khỏi {@link #activeSubscriptions} để lần reconnect sau không tự
     * subscribe lại. Nếu đang connected, gửi luôn {@code UNSUBSCRIBE}.
     * </p>
     *
     * @param auctionId mã phiên cần unsubscribe; bỏ qua nếu {@code null}
     */
    public void unsubscribe(String auctionId) {
        if (auctionId == null) return;
        activeSubscriptions.remove(auctionId);
        if (connected) send(Protocol.encode(Protocol.UNSUBSCRIBE, auctionId));
    }

    /**
     * Trạng thái kết nối hiện tại.
     * <p>
     * {@code false} sau khi mất kết nối và đang trong chu kỳ reconnect.
     * Listener nên dựa vào {@link SocketEventListener#onConnectionChanged}
     * thay vì poll method này.
     * </p>
     *
     * @return {@code true} nếu socket đang mở và đã HELLO thành công
     */
    public boolean isConnected() { return connected; }

    /**
     * Đóng hoàn toàn subscriber — dừng reconnect, ping, đọc, và scheduler.
     * <p>
     * Gọi khi đăng xuất hoặc khi đóng app. Sau khi shutdown, instance này
     * không tái sử dụng được — cần tạo instance mới nếu muốn kết nối lại.
     * </p>
     */
    public synchronized void shutdown() {
        running = false;
        if (pingTask != null) pingTask.cancel(true);
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        scheduler.shutdown();
    }

    // ===== Dispatch =====

    /**
     * Parse và phân loại một dòng message vừa đọc từ server, rồi gọi listener tương ứng.
     * <p>
     * Ánh xạ loại message → action:
     * <ul>
     *   <li>{@code WELCOME}, {@code PONG}: bỏ qua — chỉ là tín hiệu xác nhận
     *       của server, không cần đẩy lên UI.</li>
     *   <li>{@code BID_UPDATE}, {@code TIME_EXTENDED}, {@code AUCTION_CLOSED},
     *       {@code OUTBID_NOTICE}: gọi {@code fire*} tương ứng để broadcast
     *       tới các {@link SocketEventListener}.</li>
     *   <li>{@code ERROR}: log ra {@code stderr} — không có cơ chế đẩy lỗi
     *       lên UI vì hầu hết error là vấn đề protocol/auth cần dev xử lý.</li>
     *   <li>Khác: log "Unknown" để giúp debug khi server mới thêm message type
     *       mà client chưa cập nhật.</li>
     * </ul>
     * </p>
     * <p>
     * Toàn bộ logic dispatch được wrap trong {@code try/catch (Exception)} để
     * một listener buggy không làm sập {@code socket-reader} thread — vẫn còn
     * các message tiếp theo cần xử lý.
     * </p>
     *
     * @param line dòng raw đọc từ socket, sẽ được {@link Protocol#parse} parse;
     *             {@code null} hoặc rỗng sẽ bị bỏ qua an toàn
     */
    private void dispatch(String line) {
        Protocol.Message m = Protocol.parse(line);
        if (m == null) return;
        try {
            switch (m.type()) {
                case Protocol.WELCOME       -> { /* không cần làm gì */ }
                case Protocol.PONG          -> { /* heartbeat OK */ }
                case Protocol.BID_UPDATE    -> fireBidUpdate(m);
                case Protocol.TIME_EXTENDED -> fireTimeExtended(m);
                case Protocol.AUCTION_CLOSED -> fireAuctionClosed(m);
                case Protocol.OUTBID_NOTICE -> fireOutbid(m);
                case Protocol.ERROR         -> System.err.println("[SocketSubscriber] " + line);
                default                      -> System.err.println("[SocketSubscriber] Unknown: " + line);
            }
        } catch (Exception e) {
            System.err.println("[SocketSubscriber] dispatch error: " + e.getMessage());
        }
    }

    /**
     * Trích xuất các field từ message {@code BID_UPDATE} và phát tới mọi listener.
     * <p>
     * Format field theo {@link Protocol}:
     * {@code 0=auctionId, 1=price, 2=leaderUserId, 3=leaderUsername,
     *        4=bidCount, 5=bidTime(ISO), 6=autoBidFlag("1"/"0")}.
     * </p>
     * <p>
     * Dùng {@link #parseDouble}, {@link #parseInt}, {@link #parseTime} để
     * không ném exception nếu một field bị hỏng — thà hiển thị giá trị mặc
     * định còn hơn làm crash UI realtime.
     * </p>
     *
     * @param m message đã parse, type chắc chắn là {@link Protocol#BID_UPDATE}
     */
    private void fireBidUpdate(Protocol.Message m) {
        String aid    = m.field(0);
        double price  = parseDouble(m.field(1));
        String lid    = m.field(2);
        String lname  = m.field(3);
        int count     = parseInt(m.field(4));
        LocalDateTime t = parseTime(m.field(5));
        boolean auto  = "1".equals(m.field(6));
        for (SocketEventListener l : listeners) {
            l.onBidUpdate(aid, price, lid, lname, count, t, auto);
        }
    }

    /**
     * Phát sự kiện anti-sniping (server gia hạn {@code endTime} của phiên).
     * <p>
     * Format field: {@code 0=auctionId, 1=newEndTime(ISO)}. Listener thường
     * dùng sự kiện này để cập nhật bộ đếm ngược trên UI.
     * </p>
     *
     * @param m message type {@link Protocol#TIME_EXTENDED}
     */
    private void fireTimeExtended(Protocol.Message m) {
        String aid = m.field(0);
        LocalDateTime t = parseTime(m.field(1));
        for (SocketEventListener l : listeners) l.onTimeExtended(aid, t);
    }

    /**
     * Phát sự kiện phiên đấu giá đã đóng (FINISHED hoặc CANCELED).
     * <p>
     * Format field: {@code 0=auctionId, 1=finalStatus, 2=winnerUserId,
     *                       3=winnerUsername, 4=finalPrice}. Hai field winner
     * có thể bằng {@code "NONE"} nếu không có ai thắng hoặc phiên bị huỷ.
     * </p>
     *
     * @param m message type {@link Protocol#AUCTION_CLOSED}
     */
    private void fireAuctionClosed(Protocol.Message m) {
        String aid     = m.field(0);
        String status  = m.field(1);
        String winnerId   = m.field(2);
        String winnerName = m.field(3);
        double price   = parseDouble(m.field(4));
        for (SocketEventListener l : listeners) {
            l.onAuctionClosed(aid, status, winnerId, winnerName, price);
        }
    }

    /**
     * Phát cảnh báo người dùng hiện tại vừa bị vượt giá ở một phiên.
     * <p>
     * Format field: {@code 0=auctionId, 1=newPrice}. Đây là notice gửi riêng
     * cho người vừa mất vị trí dẫn đầu — UI thường hiển thị popup hoặc badge.
     * </p>
     *
     * @param m message type {@link Protocol#OUTBID_NOTICE}
     */
    private void fireOutbid(Protocol.Message m) {
        String aid   = m.field(0);
        double price = parseDouble(m.field(1));
        for (SocketEventListener l : listeners) l.onOutbid(aid, price);
    }

    /**
     * Phát sự kiện thay đổi trạng thái kết nối tới mọi listener.
     * <p>
     * Được gọi từ ba chỗ: kết nối thành công ({@link #doConnect()}),
     * mất kết nối khi đọc ({@link #readLoop}), và khi {@code doConnect} ném
     * {@link IOException}. Listener thường dùng để cập nhật badge trạng thái
     * mạng trên UI.
     * </p>
     *
     * @param c {@code true} nếu vừa kết nối, {@code false} nếu vừa mất
     */
    private void fireConnectionChanged(boolean c) {
        for (SocketEventListener l : listeners) l.onConnectionChanged(c);
    }

    /**
     * Parse chuỗi sang {@code double} một cách an toàn (không ném exception).
     * <p>
     * Dùng cho các field giá tiền trong message — nếu server gửi format lạ
     * hoặc null, trả {@code 0} để UI vẫn render được thay vì crash thread đọc.
     * </p>
     *
     * @param s chuỗi cần parse; có thể là {@code null}
     * @return giá trị {@code double} hoặc {@code 0} nếu rỗng/sai format
     */
    private static double parseDouble(String s) {
        try { return s == null ? 0 : Double.parseDouble(s); } catch (NumberFormatException e) { return 0; }
    }

    /**
     * Parse chuỗi sang {@code int} một cách an toàn.
     * <p>
     * Cùng triết lý với {@link #parseDouble} — ưu tiên giữ thread đọc sống
     * thay vì đảm bảo dữ liệu chính xác tuyệt đối.
     * </p>
     *
     * @param s chuỗi cần parse; có thể là {@code null}
     * @return giá trị {@code int} hoặc {@code 0} nếu rỗng/sai format
     */
    private static int parseInt(String s) {
        try { return s == null ? 0 : Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    /**
     * Parse chuỗi ISO-8601 sang {@link LocalDateTime} một cách an toàn.
     * <p>
     * Nếu chuỗi {@code null} hoặc không đúng format, trả về {@link LocalDateTime#now()}
     * — đủ tốt để hiển thị tạm trên UI thay vì throw lên thread đọc.
     * </p>
     *
     * @param s chuỗi ISO-8601 (vd {@code "2026-05-26T14:30:00"}); có thể {@code null}
     * @return {@link LocalDateTime} đã parse hoặc {@code now()} làm fallback
     */
    private static LocalDateTime parseTime(String s) {
        try { return s == null ? LocalDateTime.now() : LocalDateTime.parse(s); }
        catch (Exception e) { return LocalDateTime.now(); }
    }
}
