# server/ — Skeleton phía server

Package này tách hoàn toàn khỏi `client/`, chứa toàn bộ code chỉ chạy ở server (port 7070 cho REST, 7071 cho TCP Socket).

## Cấu trúc

```
server/
├── dao/         ← INTERFACE truy vấn DB (đã có)
│   ├── UserDAO.java
│   ├── ItemDAO.java
│   ├── AuctionDAO.java
│   └── BidDAO.java
│   └── impl/    ← IMPL JDBC (M1 viết)
├── db/          ← ConnectionPool, lấy java.sql.Connection (M1 viết)
├── socket/      ← TCP server :7071 (M3 viết — Trung Hiếu)
│   ├── SocketServer.java       ← ServerSocket + thread pool
│   ├── ClientSession.java      ← Quản lý 1 connection
│   ├── Protocol.java           ← Parse/encode message
│   └── SocketBroadcaster.java  ← implements Observer, gắn vào Auction
├── rest/        ← REST endpoints :7070 (M2 viết)
│   ├── App.java               ← Bootstrap framework
│   ├── AuthApi.java
│   ├── AuctionApi.java
│   ├── BidApi.java
│   └── AdminApi.java
└── service/     ← Glue layer giữa REST/Socket và DAO (M2/M3 chia)
    ├── AuctionService.java
    └── SessionManager.java     ← Map<token, userId> cho auth
```

## Phân vai

- **M1** (1 người): impl 4 DAO + `db/ConnectionPool`. Có thể test bằng `main()` riêng, không cần đợi REST/Socket.
- **M2** (1 người): REST framework (TBD: Javalin vs `HttpServer` built-in). Gọi DAO qua interface.
- **M3** (Trung Hiếu): Socket protocol theo `docs/protocol.md`. Tham chiếu DAO interface, không phụ thuộc impl.
- **M4** (1 người): client-side, ở package `client/net/`.

## Rule cứng

- Code trong `server/` KHÔNG được `import javafx.*`.
- Code trong `client/` KHÔNG được `import java.sql.*` hoặc `server.*`.
- Entity ở `model.entity.*` là SHARED — cả hai phía dùng được.

## Entry point

- Server: chạy `ServerMain.main()` (M2 viết, khởi động cả REST + Socket).
- Client: vẫn là `uet.cs2043_9.group17.Main` (JavaFX), kết nối tới server qua `client/net/`.
