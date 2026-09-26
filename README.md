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
| **Java JDK** | 25 | Project compile target Java 25 — cần JDK 25 để build từ source. Đã build sẵn jar thì JDK 17+ chạy được. Kiểm tra: `java -version` |
| **Maven** | 3.6+ | Build & quản lý dependency. Kiểm tra: `mvn -version` |
| **MySQL** | 8.0+ | Chạy ở `localhost:3306`. Bắt buộc — xem mục 4 |
| **REST API** | | Client gửi yêu cầu đến server qua REST|
| **SOCKET TCP**| | Server gửi respone về client qua Socket|


**Thư viện chính** (xem `auction-system/pom.xml`):

- **JavaFX 21.0.6** (`javafx-controls`, `javafx-fxml`) — GUI client
- **MySQL Connector/J 8.3.0** — JDBC driver
- **Gson 2.10.1** — Serialize/deserialize JSON cho REST API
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
mvn clean package
mvn clean package -DskipTests
```
(1 trong 2 cách: có test và skip test)
Sau khi build thành công, **2 file fat JAR** xuất hiện tại:

| File | Kích thước | Main-Class | Mục đích |
| :--- | :---: | :--- | :--- |
| `auction-system/target/server.jar` | ~13 MB | `uet.cs2043_9.group17.server.ServerMain` | Chạy server (REST :7070 + Socket :7071) |
| `auction-system/target/client.jar` | ~13 MB | `uet.cs2043_9.group17.client.Launcher` | Chạy client GUI JavaFX |

> **Lưu ý về JavaFX:** Fat JAR chỉ chứa native libs (`.dll`/`.so`/`.dylib`) cho **OS đã build**. Nếu build trên macOS thì jar không chạy được trên Windows — cần build lại trên máy đích bằng `mvn clean package`.

## 6. Hướng dẫn chạy

### 6.1 Cách chạy chính (dùng fat JAR)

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

### 6.2 Cách chạy dùng script bash (lúc dev)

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

## 7. Danh sách chức năng đã hoàn thành

Bảng đối chiếu theo barem chấm điểm trong [đề bài](auction-system/docs/2026-Bài%20tập%20lớn%20(1).pdf). Ký hiệu: ✅ hoàn thành — ⚠️ một phần — ❌ chưa làm.

### Chức năng bắt buộc

| # | Nội dung đánh giá | Tình trạng | Dẫn chứng trong code |
| :---: | :--- | :---: | :--- |
| 1 | Triển khai các lớp chính (User, Bidder/Seller/Admin, Item, Auction, BidTransaction…) | ✅ | `model/entity/` (13 entity, đủ cây kế thừa `User → Bidder/Seller/Admin`, `Item → Art/Electronics/Vehicle`) |
| 2 | 4 nguyên tắc OOP (Encapsulation, Inheritance, Polymorphism, Abstraction) | ✅ | Abstract class `Entity`, `User`, `Item`; interface `Observer`, `ItemFactory`, các DAO interface |
| 3 | Áp dụng design pattern phù hợp | ✅ | **Singleton** (`ApiClient`, `SocketSubscriber`), **Factory Method** (`ArtFactory`/`ElectronicsFactory`/`VehicleFactory`), **Observer** (`Subject`/`Observer` + `SocketBroadcaster`), **DAO** |
| 4 | Quản lý người dùng, sản phẩm | ✅ | Đăng ký/đăng nhập (plain text), 3 role; CRUD item — `server/rest/AuthApi.java`, `ItemApi.java`, `AdminApi.java` |
| 5 | Chức năng đấu giá (tạo phiên, bid, status `OPEN→RUNNING→FINISHED→PAID/CANCELED`, tự đóng khi hết giờ) | ✅ | `Auction.scheduleCloseTask()` dùng `SCHEDULER` tự đóng phiên; `AuctionStatusPersister` ghi mọi lần đổi trạng thái xuống DB; khi khởi động `AuctionRegistry.loadActive()` đóng các phiên đã quá giờ lúc server tắt; `AuctionApi.java`, `BidApi.java` |
| 6 | Xử lý lỗi & ngoại lệ | ✅ | Validate trong `Auction.placeBid()`, error response chuẩn trong các REST API |
| 7 | Concurrent bidding an toàn (chống lost update, rollback, race condition) | ✅ | `synchronized` trên `placeBid`, `extendTime`, `close`, `start` trong `Auction.java` |
| 8 | Realtime update qua Observer/Socket | ✅ | Socket TCP port 7071 (`SocketServer`), Observer pattern (`SocketBroadcaster` quan sát `Auction`) |
| 9 | Kiến trúc Client–Server rõ ràng | ✅ | Server: REST 7070 + Socket 7071. Client JavaFX chỉ gọi server, không truy cập DB |
| 10 | MVC (JavaFX+FXML client; Controller-Model-DAO server) | ✅ | 10 FXML + 10 controller client; 5 REST API + Service + 5 DAO server |
| 11 | Maven, coding convention, mã sạch | ✅ | `pom.xml` với `maven-shade-plugin`; JavaDoc tiếng Việt đầy đủ; tách interface/impl rõ ràng |
| 12 | Unit Test JUnit cho logic quan trọng | ✅ | 7 test file: `AuctionTest`, `AutoBidConfigTest`, `VnpayPaymentServiceTest`, `ProtocolTest`, `AuthApiTest` (REST thật trên cổng ngẫu nhiên), `AutoBidManagerTest`, `AuctionRegistryTest` |
| 13 | CI/CD GitHub Actions + test tự động | ✅ | `.github/workflows/ci.yml` (build + test mỗi push/PR) |

### Chức năng nâng cao (project có 4/4 mục)

| # | Nội dung đánh giá | Tình trạng | Dẫn chứng |
| :---: | :--- | :---: | :--- |
| 14 | Auto-Bidding (maxBid, increment, priority queue) | ✅ | `server/service/AutoBidManager.java` — proxy bidding: xếp hạng cấu hình theo `priorityComparator()` (maxBid giảm dần, hoà thì ai đăng ký trước); người đứng đầu thắng với giá = min(maxBid của họ, maxBid cao nhì + increment). Kích hoạt khi có bid mới, khi phiên bắt đầu và ngay khi lưu cấu hình. Test: `AutoBidManagerTest` |
| 15 | Anti-sniping (gia hạn phiên khi bid phút cuối) | ✅ | `Auction.placeBid()` dòng 196: nếu bid trong 30s cuối → `extendTime(30)` |
| 16 | Bid History Visualization (line chart realtime) | ✅ | `auction-detail.fxml` có `LineChart bidChart`; `AuctionDetailController` add point mỗi khi nhận event socket |



## 8. Báo cáo PDF & Video demo

- **Báo cáo PDF**: <https://drive.google.com/drive/folders/1GwqVU3CizIq1TYDPZ8RYpYK-zNowyGl_?usp=drive_link>
- **Video demo**: <https://drive.google.com/drive/folders/1Y6JD6LiOujiF76wDCgnpmq9Kg4hdaZr4?usp=drive_link>

## 9. Tài liệu

- `auction-system/docs/Phan-tich-Cascade-AutoBid.md` — phân tích chi tiết thuật toán AutoBid khi nhiều bidder cùng cấu hình
- `auction-system/docs/class-diagram-architecture.puml` — sơ đồ kiến trúc tổng thể (PlantUML)
- `auction-system/docs/class-diagram-domain.puml` — sơ đồ class domain (PlantUML)
- Class Diagram (HTML): <https://trunghieutran632007-code.github.io/ClassDiagram/>
