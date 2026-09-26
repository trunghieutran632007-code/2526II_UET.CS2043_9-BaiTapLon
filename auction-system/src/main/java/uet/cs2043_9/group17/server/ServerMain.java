package uet.cs2043_9.group17.server;

import uet.cs2043_9.group17.server.dao.impl.AuctionDAOJdbc;
import uet.cs2043_9.group17.server.dao.impl.AutoBidConfigDAOJdbc;
import uet.cs2043_9.group17.server.dao.impl.BidDAOJdbc;
import uet.cs2043_9.group17.server.dao.impl.ItemDAOJdbc;
import uet.cs2043_9.group17.server.dao.impl.UserDAOJdbc;
import uet.cs2043_9.group17.server.db.ConnectionPool;
import uet.cs2043_9.group17.server.rest.AdminApi;
import uet.cs2043_9.group17.server.rest.AuctionApi;
import uet.cs2043_9.group17.server.rest.AuthApi;
import uet.cs2043_9.group17.server.rest.BidApi;
import uet.cs2043_9.group17.server.rest.ItemApi;
import uet.cs2043_9.group17.server.rest.RestServer;
import uet.cs2043_9.group17.server.service.AuctionRegistry;
import uet.cs2043_9.group17.server.service.AuctionStatusPersister;
import uet.cs2043_9.group17.server.service.AutoBidManager;
import uet.cs2043_9.group17.server.service.SessionManager;
import uet.cs2043_9.group17.server.socket.SocketBroadcaster;
import uet.cs2043_9.group17.server.socket.SocketServer;

/**
 * Entry point cho phía server. Khởi động:
 * <ol>
 *   <li>{@link ConnectionPool} — kết nối MySQL</li>
 *   <li>4 DAO impl</li>
 *   <li>{@link SessionManager} — quản lý token</li>
 *   <li>{@link SocketServer} :7071 — push realtime</li>
 *   <li>{@link SocketBroadcaster} — bridge Observer → Socket</li>
 *   <li>{@link AuctionStatusPersister} — ghi trạng thái phiên xuống DB mỗi khi đổi</li>
 *   <li>{@link AuctionRegistry} — cache Auction in-memory, gắn observer, nạp phiên đang hoạt động</li>
 *   <li>{@link RestServer} :7070 — REST API</li>
 * </ol>
 * <p>
 * Chạy: {@code mvn exec:java -Dexec.mainClass="uet.cs2043_9.group17.server.ServerMain"}
 * hoặc Run trong IntelliJ.
 * </p>
 */
public class ServerMain {

    /**
     * Entry point của server-side. Wire-up toàn bộ stack theo thứ tự đã liệt
     * kê trong JavaDoc class.
     * <p>
     * Sau khi mọi service đã chạy, đăng ký một shutdown hook để dọn dẹp khi
     * JVM nhận SIGINT/SIGTERM: dừng REST → dừng Socket → dừng auto-bid
     * executor. Cuối cùng {@code Thread.currentThread().join()} để giữ
     * main thread không thoát (các daemon thread của REST/Socket cần main
     * thread sống để giữ JVM).
     * </p>
     *
     * @param args bỏ qua — mọi cấu hình lấy từ system property/env var
     * @throws Exception bất kỳ lỗi nào trong lúc bootstrap (DB tắt, port bị chiếm,...)
     */
    public static void main(String[] args) throws Exception {
        // 1. DB layer
        ConnectionPool pool = new ConnectionPool();
        UserDAOJdbc userDAO       = new UserDAOJdbc(pool);
        ItemDAOJdbc itemDAO       = new ItemDAOJdbc(pool);
        BidDAOJdbc bidDAO         = new BidDAOJdbc(pool, userDAO);
        AuctionDAOJdbc auctionDAO = new AuctionDAOJdbc(pool, itemDAO, userDAO, bidDAO);
        AutoBidConfigDAOJdbc autoBidDAO = new AutoBidConfigDAOJdbc(pool, userDAO);

        // 2. Service layer
        SessionManager sessions = new SessionManager();
        SocketServer socketServer = new SocketServer(SocketServer.DEFAULT_PORT, sessions);
        SocketBroadcaster broadcaster = new SocketBroadcaster(socketServer);
        AutoBidManager autoBidManager = new AutoBidManager(autoBidDAO, auctionDAO, bidDAO);
        AuctionStatusPersister statusPersister = new AuctionStatusPersister(auctionDAO);
        // Đăng ký 3 Observer:
        //   1. statusPersister — ghi trạng thái xuống DB khi phiên đổi trạng thái (đứng đầu
        //      để DB đã đúng khi client nhận AUCTION_CLOSED và tải lại danh sách)
        //   2. broadcaster — đẩy realtime sang client qua socket
        //   3. autoBidManager — counter-bid sau khi user bid
        AuctionRegistry registry = new AuctionRegistry(auctionDAO,
                statusPersister, broadcaster, autoBidManager);
        // Nạp các phiên còn hoạt động: gắn observer + đóng phiên đã quá giờ lúc server tắt
        int activeAuctions = registry.loadActive();
        System.out.println("[ServerMain] Đã nạp " + activeAuctions + " phiên đang hoạt động");

        // 3. Socket trước (REST có thể chờ phụ thuộc — ngược lại không)
        socketServer.start();

        // 4. REST endpoints
        RestServer rest = new RestServer(RestServer.DEFAULT_PORT);
        new AuthApi(userDAO, sessions).register(rest);
        new AuctionApi(auctionDAO, itemDAO, userDAO, registry, sessions).register(rest);
        new BidApi(registry, auctionDAO, bidDAO, userDAO, sessions, autoBidManager).register(rest);
        new ItemApi(itemDAO, sessions).register(rest);
        new AdminApi(userDAO, sessions).register(rest);

        // Healthcheck
        rest.get("/health", ctx -> ctx.json(200,
                new java.util.HashMap<>() {{
                    put("status", "ok");
                    put("db", pool.url());
                    put("auctions_cached", registry.size());
                    put("socket_sessions", socketServer.activeSessionCount());
                }}));

        rest.start();

        // Graceful shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("[ServerMain] Shutting down...");
            rest.shutdown();
            socketServer.shutdown();
            autoBidManager.shutdown();
        }, "shutdown-hook"));

        System.out.println();
        System.out.println("==============================================");
        System.out.println(" Auction Server READY");
        System.out.println("   REST: http://localhost:" + RestServer.DEFAULT_PORT);
        System.out.println("   Socket: tcp://localhost:" + SocketServer.DEFAULT_PORT);
        System.out.println("   DB: " + pool.url());
        System.out.println(" Healthcheck: curl http://localhost:" + RestServer.DEFAULT_PORT + "/health");
        System.out.println("==============================================");

        // Giữ tiến trình chạy
        Thread.currentThread().join();
    }
}
