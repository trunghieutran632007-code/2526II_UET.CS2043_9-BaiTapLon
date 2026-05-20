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

    /** Bắt đầu kết nối + đăng nhập với server. */
    public synchronized void connect(String userId, String token) {
        this.userId = userId;
        this.token = token;
        this.running = true;
        this.reconnectAttempts = 0;
        doConnect();
    }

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

    private static final int MAX_RECONNECT_ATTEMPTS = 10;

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

    private void sendPing() {
        if (connected) send(Protocol.encode(Protocol.PING));
    }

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

    private void fireBidUpdate(Protocol.Message m) {//Lặp qua toàn bộ server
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

    private void fireTimeExtended(Protocol.Message m) {
        String aid = m.field(0);
        LocalDateTime t = parseTime(m.field(1));
        for (SocketEventListener l : listeners) l.onTimeExtended(aid, t);
    }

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

    private void fireOutbid(Protocol.Message m) {
        String aid   = m.field(0);
        double price = parseDouble(m.field(1));
        for (SocketEventListener l : listeners) l.onOutbid(aid, price);
    }

    private void fireConnectionChanged(boolean c) {
        for (SocketEventListener l : listeners) l.onConnectionChanged(c);
    }

    private static double parseDouble(String s) {
        try { return s == null ? 0 : Double.parseDouble(s); } catch (NumberFormatException e) { return 0; }
    }

    private static int parseInt(String s) {
        try { return s == null ? 0 : Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    private static LocalDateTime parseTime(String s) {
        try { return s == null ? LocalDateTime.now() : LocalDateTime.parse(s); }
        catch (Exception e) { return LocalDateTime.now(); }
    }
}
