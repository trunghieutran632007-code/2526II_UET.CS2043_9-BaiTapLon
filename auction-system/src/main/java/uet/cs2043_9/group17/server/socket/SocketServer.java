package uet.cs2043_9.group17.server.socket;

import uet.cs2043_9.group17.server.service.SessionManager;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * TCP socket server cho realtime push các sự kiện đấu giá.
 * <p>
 * Mở {@link ServerSocket} ở port mặc định {@link #DEFAULT_PORT} (7071). Mỗi
 * kết nối được giao cho 1 {@link ClientSession} chạy trên thread riêng (cached
 * pool). Việc broadcast diễn ra trên 1 thread riêng ({@link #broadcastPool}) để
 * không block thread đang giữ lock của {@link uet.cs2043_9.group17.model.entity.Auction}.
 * </p>
 * <p>
 * <b>Sử dụng:</b>
 * <pre>{@code
 *   SessionManager sm = new SessionManager();
 *   SocketServer socketServer = new SocketServer(SocketServer.DEFAULT_PORT, sm);
 *   socketServer.start();
 *   // ... khi shutdown:
 *   socketServer.shutdown();
 * }</pre>
 * </p>
 */
public class SocketServer {

    public static final int DEFAULT_PORT = 7071;

    private final int port;
    private final SessionManager sessionManager;

    /** Pool cho các thread mỗi-connection. Cached vì số client biến động. */
    private final ExecutorService connectionPool;

    /** Pool 1 thread cho broadcast (tách khỏi Auction lock). */
    private final ExecutorService broadcastPool;

    /** Tập session đã xác thực (sau HELLO). */
    private final Set<ClientSession> sessions = ConcurrentHashMap.newKeySet();//Cho phép nhiều thread thêm/xoá song song(không cần synchronized)

    private ServerSocket serverSocket;
    private Thread acceptThread;
    private volatile boolean running;

    /**
     * Khởi tạo server (chưa start).
     * <p>
     * Hai thread-pool nội bộ được tạo ngay tại đây thay vì lazy ở {@link #start}
     * để các method như {@link #broadcast} có thể được gọi an toàn ngay cả nếu
     * caller vô tình gọi trước {@code start()} (tránh NPE).
     * </p>
     * <p>
     * Cả hai pool đều dùng daemon thread — không cản trở JVM shutdown nếu user
     * quên gọi {@link #shutdown}.
     * </p>
     *
     * @param port           cổng TCP cần lắng nghe (vd {@link #DEFAULT_PORT})
     * @param sessionManager service xác thực token, được truyền tiếp cho mỗi
     *                       {@link ClientSession} khi xử lý {@code HELLO}
     */
    public SocketServer(int port, SessionManager sessionManager) {
        this.port = port;
        this.sessionManager = sessionManager;
        this.connectionPool = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "socket-client");
            t.setDaemon(true);
            return t;
        });
        this.broadcastPool = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "socket-broadcast");
            t.setDaemon(true);
            return t;
        });
    }

    /** Khởi động server. Không block — accept loop chạy trên thread riêng. */
    public void start() throws IOException {
        if (running) return;
        this.serverSocket = new ServerSocket(port);
        this.running = true;
        this.acceptThread = new Thread(this::acceptLoop, "socket-acceptor");
        this.acceptThread.setDaemon(true);
        this.acceptThread.start();
        System.out.println("[SocketServer] Listening on :" + port);
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                ClientSession session = new ClientSession(socket, this, sessionManager);
                connectionPool.submit(session);
            } catch (IOException e) {
                if (running) {
                    System.err.println("[SocketServer] Accept error: " + e.getMessage());
                }
                // running = false → đang shutdown, thoát loop bình thường
            }
        }
    }

    /** Gọi từ {@code ClientSession#handleHello} sau khi xác thực thành công. */
    void registerSession(ClientSession s) {
        sessions.add(s);
    }

    /** Gọi từ {@link ClientSession#close} khi session kết thúc. */
    void unregisterSession(ClientSession s) {
        sessions.remove(s);
    }

    /**
     * Gửi message tới mọi session đang subscribe {@code auctionId}.
     * Việc gửi diễn ra bất đồng bộ trên {@link #broadcastPool}.
     */
    public void broadcast(String auctionId, String message) {
        broadcastPool.submit(() -> {
            for (ClientSession s : sessions) {
                if (s.subscriptions().contains(auctionId)) {
                    s.send(message);
                }
            }
        });
    }

    /**
     * Gửi message tới mọi session của {@code userId} (1 user có thể mở nhiều client).
     * Dùng cho {@code OUTBID_NOTICE}.
     */
    public void sendToUser(String userId, String message) {
        if (userId == null) return;
        broadcastPool.submit(() -> {
            for (ClientSession s : sessions) {
                if (userId.equals(s.userId())) {
                    s.send(message);
                }
            }
        });
    }

    /** Số session đang hoạt động (dùng cho test / admin monitoring). */
    public int activeSessionCount() {
        return sessions.size();
    }

    /** Đóng server và toàn bộ session. */
    public void shutdown() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) { }
        for (ClientSession s : sessions) {
            s.close();
        }
        connectionPool.shutdown();
        broadcastPool.shutdown();
        try {
            if (!connectionPool.awaitTermination(2, TimeUnit.SECONDS)) {
                connectionPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println("[SocketServer] Stopped");
    }
}
