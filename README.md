# 2526II_UET.CS2043_9-BaiTapLon — Hệ thống đấu giá trực tuyến (Auction System)

## Thành viên nhóm 17

| Mã sinh viên | Họ và tên |
| :--- | :--- |
| 25021769 | Trần Trung Hiếu  — Nhóm trưởng |
| 25021720 | Tô Hải Đăng |
| 25021762 | Nguyễn Mậu Hiếu |
| 25021776 | Nguyễn Tiến Hoàng |

| Vai trò | Số lượng | Nhiệm vụ chính |
| :--- | :----: | :--- |
| Backend & Database | 2 người | Quản lý logic Server, cấu trúc CSDL, REST API / Socket, xử lý đồng thời, AutoBid |
| Frontend & Client | 2 người | Xây dựng GUI JavaFX, tích hợp FXML, biểu đồ realtime và giao tiếp với Server |

Class Diagram: <https://trunghieutran632007-code.github.io/ClassDiagram/>

---

## 1. Mô tả bài toán và phạm vi hệ thống

Hệ thống đấu giá trực tuyến cho phép nhiều người dùng cùng tham gia đặt giá trên một vật phẩm theo thời gian thực. Các vai trò trong hệ thống:

- **Bidder (người đấu giá):** Xem danh sách phiên đấu giá, đặt giá thủ công hoặc cấu hình AutoBid (đặt giá tự động đến mức giá tối đa).
- **Seller (người bán):** Đăng vật phẩm (Art / Electronics / Vehicle), tạo phiên đấu giá với giá khởi điểm và bước giá, đóng / huỷ phiên.
- **Admin:** Quản lý người dùng (đổi role, suspend / unsuspend).

Phạm vi triển khai theo mô hình **Client–Server** chạy trên cùng máy hoặc qua mạng LAN. Server expose **REST API** (port 7070) cho các thao tác CRUD, và **Socket TCP** (port 7071) để **push realtime** các sự kiện đấu giá (giá mới, phiên đóng, AutoBid kích hoạt). Client JavaFX subscribe socket để cập nhật UI tức thì không cần polling.

## 2. Công nghệ sử dụng và yêu cầu môi trường

| Thành phần | Phiên bản tối thiểu | Ghi chú |
| :--- | :--- | :--- |
| **Java JDK** | 17+ (khuyến nghị 21+) | Project compile target Java 25 — cần JDK 25 để build từ source. Đã build sẵn jar thì JDK 17+ chạy được. Kiểm tra: `java -version` |
| **Maven** | 3.6+ | Build & quản lý dependency. Kiểm tra: `mvn -version` |
| **MySQL** | 8.0+ | Chạy ở `localhost:3306`. Bắt buộc — xem mục 4 |
| **Bash** | — | macOS/Linux có sẵn. **Windows phải cài [Git for Windows](https://git-scm.com/download/win)** để có Git Bash (chỉ cần cho `run-*.sh`; nếu chạy bằng `java -jar` thì không cần) |

**Thư viện chính** (xem `auction-system/pom.xml`):

- **JavaFX 21.0.6** (`javafx-controls`, `javafx-fxml`) — GUI client
- **MySQL Connector/J 8.3.0** — JDBC driver
- **Gson 2.10.1** — Serialize/deserialize JSON cho REST API
- **jBCrypt 0.4** — Hash mật khẩu
- **JUnit 5.10** — Unit test
- **maven-shade-plugin 3.5.1** — Đóng gói fat JAR

## 3. Cấu trúc thư mục và module chính

```
2526II_UET.CS2043_9-BaiTapLon/
├── README.md                    ← file này
└── auction-system/              ← Maven project
    ├── pom.xml
    ├── schema.sql               ← script tạo DB + bảng
    ├── run-server.sh            ← script chạy server (dev)
    ├── run-client.sh            ← script chạy 1 client (dev)
    ├── run-clients.sh           ← script chạy N client song song (dev)
    ├── docs/                    ← tài liệu phân tích & PUML diagram
    ├── src/main/java/uet/cs2043_9/group17/
    │   ├── client/              ← phía Client
    │   │   ├── Launcher.java          (entry point JavaFX)
    │   │   ├── Main.java              (Application class)
    │   │   ├── controller/            (10 FXML controller: Login, Register, Main, AuctionDetail, ...)
    │   │   └── net/                   (ApiClient gọi REST + SocketSubscriber nhận event)
    │   ├── server/              ← phía Server
    │   │   ├── ServerMain.java        (wire-up toàn bộ stack)
    │   │   ├── db/                    (ConnectionPool)
    │   │   ├── dao/ + dao/impl/       (5 DAO: User/Item/Auction/Bid/AutoBidConfig)
    │   │   ├── service/               (AuctionRegistry, AutoBidManager, SessionManager)
    │   │   ├── rest/                  (5 API: Auth/Auction/Bid/Item/Admin + RestServer)
    │   │   ├── socket/                (SocketServer push realtime, Protocol, Broadcaster)
    │   │   └── util/                  (Json, Dto)
    │   ├── model/entity/        ← 13 entity (User, Bidder, Seller, Admin, Auction, Item, ...)
    │   ├── factory/             ← Factory pattern (ArtFactory, ElectronicsFactory, VehicleFactory)
    │   ├── observer/            ← Observer pattern (Subject + Observer interface)
    │   └── payment/             ← VnpayPaymentService
    └── src/main/resources/
        ├── fxml/                ← 10 file FXML giao diện
        └── img/                 ← ảnh giao diện
```

## 4. Setup MySQL (BẮT BUỘC trước khi chạy server)

Server kết nối tới MySQL ở `localhost:3306`, database `my_app`, mặc định user `root` / password `12345678` (config có thể override — xem phần 6).

### Cài MySQL

| OS | Lệnh |
| :--- | :--- |
| macOS (Homebrew) | `brew install mysql && brew services start mysql` |
| Ubuntu / Debian | `sudo apt install mysql-server && sudo systemctl start mysql` |
| Windows | Tải [MySQL Installer](https://dev.mysql.com/downloads/installer/), chọn MySQL Server 8.0+ |

### Tạo database và bảng

```bash
cd auction-system
mysql -u root -p < schema.sql
```

Script `schema.sql` sẽ `CREATE DATABASE IF NOT EXISTS my_app` rồi tạo các bảng `users`, `items`, `auctions`, `bids`, `auto_bid_configs`.

### Đổi credential nếu cần

Nếu MySQL của bạn dùng user/password khác `root` / `12345678`, override qua **system property** hoặc **env var** lúc chạy server:

```bash
# Cách 1: system property (-D)
java -Ddb.url=jdbc:mysql://localhost:3306/my_app \
     -Ddb.user=your_user \
     -Ddb.password=your_pass \
     -jar auction-system/target/server.jar

# Cách 2: env var
DB_URL=jdbc:mysql://localhost:3306/my_app \
DB_USER=your_user \
DB_PASSWORD=your_pass \
java -jar auction-system/target/server.jar
```

## 5. Build & vị trí file .jar

Từ thư mục `auction-system/`:

```bash
mvn clean package -DskipTests
```

Sau khi build thành công, **2 file fat JAR** xuất hiện tại:

| File | Kích thước | Main-Class | Mục đích |
| :--- | :---: | :--- | :--- |
| `auction-system/target/server.jar` | ~13 MB | `uet.cs2043_9.group17.server.ServerMain` | Chạy server (REST :7070 + Socket :7071) |
| `auction-system/target/client.jar` | ~13 MB | `uet.cs2043_9.group17.client.Launcher` | Chạy client GUI JavaFX |

> **Lưu ý về JavaFX:** Fat JAR chỉ chứa native libs (`.dll`/`.so`/`.dylib`) cho **OS đã build**. Nếu build trên macOS thì jar không chạy được trên Windows — cần build lại trên máy đích bằng `mvn clean package`.

## 6. Hướng dẫn chạy

### 6.1 Cách chạy chính (dùng fat JAR — phù hợp khi chấm bài)

Mở **2 cửa sổ terminal**, đảm bảo MySQL đã chạy:

```bash
# Cửa sổ 1: server
cd auction-system
java -jar target/server.jar

# Cửa sổ 2: client (mỗi lệnh mở 1 cửa sổ JavaFX)
cd auction-system
java -jar target/client.jar

# Mở thêm client để demo concurrent bidding: lặp lại lệnh trên ở cửa sổ 3, 4...
```

Tham số tuỳ chọn (truyền cho client để trỏ tới server ở máy khác):

```bash
java -Dapi.base=http://192.168.1.10:7070 \
     -Dsocket.host=192.168.1.10 \
     -Dsocket.port=7071 \
     -jar target/client.jar
```

### 6.2 Cách chạy dùng script bash (tiện cho developer)

Script sẽ tự build lại bằng `mvn clean package` rồi chạy từ classpath — chậm hơn `java -jar` 1 lần build nhưng cập nhật ngay code mới mỗi lần chạy:

```bash
# Cửa sổ 1: server
cd auction-system
./run-server.sh

# Cửa sổ 2: chạy N client cùng lúc (N từ 1 đến 10)
./run-clients.sh 2     # mở 2 client trong 2 terminal mới
./run-client.sh        # chỉ 1 client
```

### 6.3 Hỗ trợ OS

| OS | Cách chạy `java -jar` | Cách chạy `./run-*.sh` |
| :--- | :---: | :---: |
| **macOS** | ✅ | ✅ |
| **Linux** (Ubuntu/Fedora/...) | ✅ | ✅ (gnome-terminal/konsole/xterm) |
| **Windows + Git Bash** | ✅ | ✅ |
| **Windows + PowerShell/cmd** | ✅ | ❌ (cài Git Bash) |
| **Windows + WSL** | ⚠️ JavaFX cần X server | ⚠️ |

## 7. Danh sách chức năng đã hoàn thành

### Authentication
- Đăng ký tài khoản (Bidder / Seller), mật khẩu hash bằng **bcrypt**
- Đăng nhập / đăng xuất, quản lý session bằng token (`SessionManager`)
- Phân quyền theo role (BIDDER / SELLER / ADMIN)

### Quản lý vật phẩm (Item)
- Seller đăng vật phẩm với 3 loại: **Art**, **Electronics**, **Vehicle** — sử dụng **Factory Pattern** (`ArtFactory`, `ElectronicsFactory`, `VehicleFactory`)
- Liệt kê vật phẩm theo seller, kèm ảnh

### Quản lý phiên đấu giá (Auction)
- Seller tạo phiên đấu giá với giá khởi điểm, bước giá, thời gian
- Liệt kê / xem chi tiết phiên đấu giá
- Đóng phiên (manual close) / huỷ phiên (cancel)
- Trạng thái: `PENDING`, `ACTIVE`, `CLOSED`, `CANCELLED` (`AuctionStatus`)

### Đặt giá (Bidding) — tính năng cốt lõi
- **Manual Bid**: Bidder đặt giá thủ công, validate bước giá tối thiểu
- **AutoBid**: Bidder cấu hình mức giá tối đa, hệ thống tự đặt giá thay khi có người bid cao hơn (`AutoBidManager`)
- **Cascade AutoBid**: Khi nhiều bidder cùng cấu hình AutoBid, hệ thống xử lý chuỗi counter-bid liên tiếp đến khi đạt giới hạn (xem `docs/Phan-tich-Cascade-AutoBid.md`)
- Xử lý **concurrent bidding** với synchronization ở tầng `AuctionRegistry`

### Realtime Update
- **Socket TCP** push event tới các client subscribe (`SocketServer` + `SocketBroadcaster`)
- Sự kiện: `BID_PLACED`, `AUCTION_CLOSED`, `AUCTION_CANCELLED`, `AUTOBID_TRIGGERED`
- Ứng dụng **Observer Pattern** (`Subject` / `Observer`): Auction là Subject, SocketBroadcaster là Observer
- Client cập nhật UI tức thì không cần polling

### Admin
- Liệt kê tất cả người dùng
- Đổi role của user
- Suspend / unsuspend user

### Thanh toán
- Tích hợp **VNPay** qua `VnpayPaymentService` (mock / sandbox)
- Màn hình thanh toán JavaFX (`PaymentController` + `payment.fxml`)

### Kỹ thuật & kiến trúc
- Kiến trúc **3 tầng**: Controller (REST API) → Service → DAO (JDBC) → MySQL
- **Dependency Injection thủ công** ở `ServerMain` (constructor injection)
- **REST API JSON** chuẩn dùng `com.sun.net.httpserver.HttpServer` (không dùng framework nặng)
- **Graceful shutdown** với JVM shutdown hook
- **Healthcheck endpoint**: `GET /health`
- Unit test cho `Auction`, `AutoBidConfig`, `VnpayPaymentService`, `Protocol`

## 8. Troubleshoot thường gặp

**`'mvn' is not recognized` / `mvn: command not found`** — chưa cài Maven hoặc chưa thêm vào PATH. Tải [Maven](https://maven.apache.org/download.cgi) và thêm `MAVEN_HOME/bin` vào PATH.

**`Error: JavaFX runtime components are missing`** — đang chạy nhầm `Main` thay vì `Launcher`. Khi dùng jar thì `java -jar client.jar` đã tự gọi `Launcher` (đã set trong manifest). Nếu vẫn lỗi, kiểm tra Java đang dùng có phải Java 17+ không (`java -version`).

**`Communications link failure` / `Access denied for user`** — MySQL chưa chạy hoặc sai user/password. Khởi động MySQL service và check lại user/password (xem mục 4 để override).

**`Unknown database 'my_app'`** — chưa import `schema.sql`. Chạy: `mysql -u root -p < auction-system/schema.sql`.

**`Address already in use: 7070` (hoặc 7071)** — port đã bị chiếm bởi instance server cũ chưa tắt. Tìm process đang dùng:
- macOS/Linux: `lsof -i :7070` rồi `kill -9 <PID>`
- Windows (Git Bash): `netstat -ano | grep 7070`

**Bash báo `bad interpreter: No such file or directory`** — file `.sh` bị CRLF do Git on Windows. Đã có cơ chế self-heal trong script tự fix lần chạy đầu; nếu vẫn lỗi, chạy thủ công:
```bash
sed -i 's/\r$//' auction-system/run-*.sh
```

**`UnsatisfiedLinkError: libprism_*.dylib ... incompatible architecture`** — jar được build trên Mac Intel nhưng đang chạy trên Mac M1 (hoặc ngược lại). Build lại trên đúng OS đích: `mvn clean package -DskipTests`.

## 9. Báo cáo PDF & Video demo

- **Báo cáo PDF**: _(đang cập nhật)_
- **Video demo**: _(đang cập nhật)_

## 10. Tài liệu nội bộ

- `auction-system/docs/Phan-tich-Cascade-AutoBid.md` — phân tích chi tiết thuật toán AutoBid khi nhiều bidder cùng cấu hình
- `auction-system/docs/class-diagram-architecture.puml` — sơ đồ kiến trúc tổng thể (PlantUML)
- `auction-system/docs/class-diagram-domain.puml` — sơ đồ class domain (PlantUML)
- Class Diagram (HTML): <https://trunghieutran632007-code.github.io/ClassDiagram/>
