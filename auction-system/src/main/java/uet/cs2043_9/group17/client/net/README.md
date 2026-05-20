# client/net/ — Mạng phía client

Package này là TẦNG DUY NHẤT phía client được phép giao tiếp ra mạng. Các controller (sau khi rename `controller_DEMO` → `client/controller`) chỉ gọi qua đây, KHÔNG tự mở `Socket` hay `HttpClient`.

## Sẽ có

- `ApiClient.java` — wrap `java.net.http.HttpClient`, gọi REST endpoints. Trả về kết quả đã parse thành entity (`Auction`, `User`, …). M4 viết.
- `SocketSubscriber.java` — 1 thread giữ kết nối tới `:7071`, gửi `HELLO`/`SUBSCRIBE`/`PING`, nhận message rồi dispatch ra `SocketEventListener`. M4 viết.
- `SocketEventListener.java` — interface gồm `onBidUpdate`, `onAuctionClosed`, `onTimeExtended`, `onOutbid`. `AuctionDetailController` implements interface này.

## Rule cứng

- KHÔNG `import java.sql.*`.
- KHÔNG `import uet.cs2043_9.group17.server.*`.
- Mọi method gọi network phải off-thread (dùng `CompletableFuture` hoặc `Task<T>`), KHÔNG block JavaFX Application Thread.
- Khi nhận event từ socket, dispatch về JavaFX thread bằng `Platform.runLater()`.

## Tham chiếu

- Protocol message format: [`docs/protocol.md`](../../../../../../../docs/protocol.md)
- Endpoint REST (sẽ có): docs do M2 cung cấp.
