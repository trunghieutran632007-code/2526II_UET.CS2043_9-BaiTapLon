package uet.cs2043_9.group17.server.socket;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.server.service.SessionManager;

import java.time.LocalDateTime;
import java.util.Scanner;

/**
 * Demo runner để M3 test {@link SocketServer} mà không cần REST/DAO sẵn.
 * <p>
 * Cách chạy:
 * <pre>{@code
 *   mvn compile exec:java -Dexec.mainClass="uet.cs2043_9.group17.server.socket.SocketDemo"
 * }</pre>
 * Hoặc trong IntelliJ: chuột phải → Run.
 * </p>
 * <p>
 * Sau khi server chạy, mở 1 terminal khác và test bằng {@code nc}:
 * <pre>{@code
 *   nc localhost 7071
 *   HELLO|u-demo|TOKEN_DEMO
 *   SUBSCRIBE|AUC-DEMO
 *   PING
 * }</pre>
 * Và gõ {@code bid} vào terminal đang chạy server để giả lập một lượt bid mới
 * → bạn sẽ thấy {@code BID_UPDATE} hiện ra ở terminal {@code nc}.
 * </p>
 * <p>
 * <b>File này KHÔNG phải production entry point</b> — `ServerMain` thực sự sẽ
 * do M2 viết, bootstrap cả REST + Socket + DAO. File này chỉ để smoke-test
 * tầng Socket độc lập.
 * </p>
 */
public class SocketDemo {

    private static final String DEMO_TOKEN  = "TOKEN_DEMO";
    private static final String DEMO_USERID = "u-demo";
    private static final String DEMO_AUCTID = "AUC-DEMO";

    /**
     * Entry point của demo. Khởi tạo nhanh stack socket (SessionManager →
     * SocketServer → SocketBroadcaster) cùng một {@link Auction} giả, sau đó
     * vào REPL trên stdin để mô phỏng bid / close / quit.
     * <p>
     * Tham số dòng lệnh hiện không dùng — mọi cấu hình hard-coded để demo
     * chạy được ngay không cần đối số.
     * </p>
     *
     * @param args bỏ qua
     * @throws Exception bất kỳ lỗi nào trong lúc bootstrap (port bị chiếm,...)
     */
    public static void main(String[] args) throws Exception {
        SessionManager sm = new SessionManager();
        // Inject token cố định để dễ test bằng netcat
        injectFixedToken(sm, DEMO_TOKEN, DEMO_USERID);

        SocketServer server = new SocketServer(SocketServer.DEFAULT_PORT, sm);
        SocketBroadcaster broadcaster = new SocketBroadcaster(server);

        server.start();

        // Tạo 1 Auction giả để demo Observer → Socket broadcast
        Auction demo = new Auction(
                DEMO_AUCTID, 1_000_000, 500_000,
                LocalDateTime.now().minusMinutes(1),     // đã start
                LocalDateTime.now().plusMinutes(30)
        );
        demo.addObserver(broadcaster);

        Bidder fakeBidder = new Bidder(
                "u-demo-bidder", LocalDateTime.now(),
                "demo_bidder", "demo@test.local",
                "x", "BIDDER"
        );

        System.out.println();
        System.out.println("==========================================");
        System.out.println(" SocketDemo READY on :7071");
        System.out.println(" Token để HELLO: " + DEMO_TOKEN);
        System.out.println(" User ID:        " + DEMO_USERID);
        System.out.println(" Auction ID:     " + DEMO_AUCTID);
        System.out.println("------------------------------------------");
        System.out.println(" Lệnh tại đây:");
        System.out.println("   bid <amount>     — giả lập 1 bid mới");
        System.out.println("   close            — đóng phiên");
        System.out.println("   sessions         — đếm số client đang kết nối");
        System.out.println("   quit             — dừng server");
        System.out.println("==========================================");
        System.out.println();

        try (Scanner sc = new Scanner(System.in)) {
            double price = 1_000_000;
            while (sc.hasNextLine()) {
                String line = sc.nextLine().trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split("\\s+");
                switch (parts[0]) {
                    case "bid" -> {
                        if (parts.length >= 2) {
                            try { price = Double.parseDouble(parts[1]); }
                            catch (NumberFormatException e) { price += 100_000; }
                        } else {
                            price += 100_000;
                        }
                        if (demo.placeBid(fakeBidder, price)) {
                            System.out.println("[OK] Bid " + (long) price + " → đã broadcast");
                        } else {
                            System.out.println("[FAIL] Bid không hợp lệ (phiên đóng / giá thấp)");
                        }
                    }
                    case "close"    -> { demo.close(); System.out.println("[OK] Đã đóng phiên"); }
                    case "sessions" -> System.out.println("Active sessions: " + server.activeSessionCount());
                    case "quit", "exit" -> {
                        server.shutdown();
                        return;
                    }
                    default -> System.out.println("Không hiểu lệnh: " + parts[0]);
                }
            }
        } finally {
            server.shutdown();
        }
    }

    /**
     * Hack reflection để chèn token cố định vào SessionManager — chỉ phục vụ
     * demo nên không add API public cho việc này.
     */
    private static void injectFixedToken(SessionManager sm, String token, String userId) {
        // Đơn giản nhất: cấp 1 token tạm rồi log ra, KHÔNG cần reflection
        // → demo dùng cách: gọi issueToken và in ra cho user copy
        String real = sm.issueToken(userId);
        System.out.println("[Init] Token thực cho " + userId + " = " + real);
        System.out.println("[Init] (gõ token trên thay vì " + token + " khi HELLO)");
    }
}
