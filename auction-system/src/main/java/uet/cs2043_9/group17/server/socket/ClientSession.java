package uet.cs2043_9.group17.server.socket;

import uet.cs2043_9.group17.server.service.SessionManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Đại diện cho một kết nối TCP đang mở giữa server và 1 client.
 * <p>
 * Mỗi instance chạy trên 1 thread riêng (do {@link SocketServer} đẩy vào
 * thread pool). Vòng đời:
 * <ol>
 *   <li>Client connect → {@code ClientSession} mới được tạo.</li>
 *   <li>Vòng lặp {@code readLine}: parse, dispatch theo {@code type}.</li>
 *   <li>Khi {@code readLine} trả {@code null} hoặc ném {@link IOException}
 *       (client disconnect, server shutdown), gọi {@link #close()}.</li>
 * </ol>
 * </p>
 * <p>
 * <b>State:</b> {@link #userId} bắt đầu là {@code null}; chỉ set sau khi
 * {@code HELLO} thành công. Các message khác trước {@code HELLO} bị từ chối.
 * </p>
 */
public class ClientSession implements Runnable {

    private final Socket socket;
    private final BufferedReader in;
    private final PrintWriter out;
    private final SocketServer server;
    private final SessionManager sessionManager;

    /** {@code null} cho tới khi client xác thực thành công qua {@code HELLO}. */
    private volatile String userId;

    /** Tập các phiên đấu giá mà client này đang theo dõi (để biết khi nào broadcast). */
    private final Set<String> subscriptions = ConcurrentHashMap.newKeySet();

    /**
     * Khởi tạo session cho một kết nối TCP vừa được {@link SocketServer} chấp nhận.
     * <p>
     * Mở sẵn input/output stream với encoding UTF-8 — đảm bảo client gửi tiếng
     * Việt hoặc ký tự special không bị mojibake. Lưu ý {@link PrintWriter} dùng
     * {@code autoFlush = false} (tham số thứ 2) — caller phải tự gọi
     * {@code flush()} sau mỗi message (xem {@link #send(String)}).
     * </p>
     *
     * @param socket         socket vừa được {@code accept()} từ {@link java.net.ServerSocket}
     * @param server         tham chiếu ngược về server để register/unregister session
     * @param sessionManager service xác thực token (dùng trong {@code HELLO})
     * @throws IOException nếu không lấy được input/output stream từ socket
     */
    public ClientSession(Socket socket, SocketServer server, SessionManager sessionManager) throws IOException {
        this.socket = socket;
        this.server = server;
        this.sessionManager = sessionManager;
        this.in  = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), false);
    }

    @Override
    public void run() { //đọc từng dòng từ
        try {
            String line;
            while ((line = in.readLine()) != null) {
                try {
                    handle(line);//Phân loại message (HELLO,SUBSCRIBE...)
                } catch (Exception ex) {
                    send(Protocol.encode(Protocol.ERROR, Protocol.ERR_MALFORMED, ex.getMessage()));
                }
            }
        } catch (IOException ignored) {
            // Client đột ngột ngắt — coi như close bình thường
        } finally {
            close();
        }
    }

    private void handle(String line) {
        Protocol.Message msg = Protocol.parse(line);
        if (msg == null) return;

        // Mọi message trước HELLO (trừ chính HELLO) đều bị từ chối
        if (userId == null && !Protocol.HELLO.equals(msg.type())) {// userId khác null <=> đã HELLO trước đó
            send(Protocol.encode(Protocol.ERROR, Protocol.ERR_NOT_HELLO,
                    "Cần gửi HELLO trước"));
            return;
        }

        switch (msg.type()) { //Phân loại message
            case Protocol.HELLO       -> handleHello(msg);
            case Protocol.SUBSCRIBE   -> handleSubscribe(msg);
            case Protocol.UNSUBSCRIBE -> handleUnsubscribe(msg);
            case Protocol.PING        -> send(Protocol.encode(Protocol.PONG));
            default -> send(Protocol.encode(Protocol.ERROR, Protocol.ERR_MALFORMED,
                    "Unknown message type: " + msg.type()));
        }
    }

    private void handleHello(Protocol.Message msg) {
        String claimedUid = msg.field(0);
        String token      = msg.field(1);

        Optional<String> verified = sessionManager.verifyToken(token);//Kiểm tra token có hợp lệ không ?
        if (verified.isEmpty() || !verified.get().equals(claimedUid)) {
            send(Protocol.encode(Protocol.ERROR, Protocol.ERR_AUTH_FAILED,
                    "Token không hợp lệ hoặc đã hết hạn"));
            close();
            return;
        }
        //Nếu token đúng, server gọi:
        this.userId = claimedUid;//HELLO xong, gắn userId
        server.registerSession(this);
        send(Protocol.encode(Protocol.WELCOME, userId));
    }

    private void handleSubscribe(Protocol.Message msg) {
        String auctionId = msg.field(0);
        if (auctionId == null || auctionId.isBlank()) {
            send(Protocol.encode(Protocol.ERROR, Protocol.ERR_MALFORMED, "SUBSCRIBE thiếu auctionId"));
            return;
        }
        subscriptions.add(auctionId);// thêm vào danh sách các phiên đang theo dõi
    }

    private void handleUnsubscribe(Protocol.Message msg) {
        String auctionId = msg.field(0);
        if (auctionId != null) subscriptions.remove(auctionId);
    }

    /**
     * Gửi 1 message tới client. {@code synchronized} để tránh interleave khi
     * nhiều thread broadcast cùng lúc tới cùng một session.
     */
    public synchronized void send(String message) {
        out.println(message);
        out.flush();
        if (out.checkError()) {
            // Ghi lỗi (thường do client đã đóng socket) — đóng session để dọn dẹp
            close();
        }
    }

    public void close() {
        server.unregisterSession(this);
        try { socket.close(); } catch (IOException ignored) { }
    }

    /**
     * Trả về id của user đang dùng kết nối này, hoặc {@code null} nếu chưa xác thực.
     * <p>
     * Dùng từ {@link SocketServer#sendToUser(String, String)} để filter các
     * session khớp với user cần gửi notice riêng (vd: {@code OUTBID_NOTICE}).
     * </p>
     *
     * @return userId sau khi {@code HELLO} thành công, hoặc {@code null}
     */
    public String userId() { return userId; }

    /**
     * Trả về tập các {@code auctionId} mà session này đang theo dõi.
     * <p>
     * Dùng từ {@link SocketServer#broadcast(String, String)} để chỉ gửi message
     * cho các session đang quan tâm tới phiên đó. Tập trả về là tham chiếu
     * trực tiếp ({@link ConcurrentHashMap#newKeySet()}) — caller có thể đọc
     * thread-safe nhưng không nên sửa từ ngoài.
     * </p>
     *
     * @return tập rỗng nếu chưa subscribe phiên nào (không bao giờ {@code null})
     */
    public Set<String> subscriptions() { return subscriptions; }

    /**
     * Kiểm tra session đã xác thực thành công qua {@code HELLO} hay chưa.
     *
     * @return {@code true} nếu đã có {@link #userId}, ngược lại {@code false}
     */
    public boolean isAuthenticated() { return userId != null; }
}
