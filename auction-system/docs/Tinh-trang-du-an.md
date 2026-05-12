# TÌNH TRẠNG DỰ ÁN

**Hệ thống đấu giá trực tuyến — Nhóm 17 / CS2043**
*Báo cáo đối chiếu với rubric chấm điểm trong đề bài*

---

## 1. Tóm tắt nhanh

Đã làm tốt nền tảng OOP, Observer pattern, DB schema, và phần lớn UI. Lỗ hổng lớn nhất là kiến trúc Client–Server, Unit Test, CI/CD, và một số chức năng nâng cao chưa được wire-up.

---

## 2. Đối chiếu rubric — Mục bắt buộc

| #  | Tiêu chí | Điểm | Status | Ghi chú |
|----|----------|------|--------|---------|
| 1  | Lớp chính (User/Bidder/Seller/Admin, Item, Auction, BidTransaction) | 0.5 | ✓ Đủ | Entity, User, 3 loại Item, Auction, BidTransaction, AutoBidConfig đều có |
| 2  | OOP (Encapsulation, Inheritance, Polymorphism, Abstraction) | 1.0 | ✓ Đủ | `printInfo()` abstract + override; field private + getter/setter |
| 3  | Design Pattern | 1.0 | ✓ Đủ | Observer ✓; Singleton ✓ (DatabaseController dùng Bill Pugh idiom); Factory ✓ (ItemFormController dùng ArtFactory/ElectronicsFactory/VehicleFactory) |
| 4  | Quản lý người dùng + sản phẩm | 1.0 | ✓ Đủ | User mgmt OK; UI Seller thêm/sửa/xóa Item ✓ (`seller-items.fxml` + `item-form.fxml`); UI Admin quản lý user (đình chỉ, đổi vai trò) + huỷ phiên ✓ (`admin-dashboard.fxml` + `AdminController` + `DatabaseController.getAllUsers()`) |
| 5  | Chức năng đấu giá | 1.0 | ◐ Một phần | UI tạo phiên cho Seller ✓ (`auction-form.fxml` + `AuctionFormController` dùng `Seller.createAuction()`); UI đặt giá có nhưng chạy mock data, chưa wire vào DB; scheduler tự đóng phiên ✓ (shared SCHEDULER + `scheduleCloseTask` trong constructor) |
| 6  | Xử lý lỗi & ngoại lệ | 1.0 | ◐ Một phần | Validate giá hợp lệ ✓; thiếu xử lý lỗi DB/connection có hệ thống |
| 7  | Concurrent bidding | 1.0 | ✓ Đủ | `synchronized` trên `Auction.placeBid()` |
| 8  | Realtime Update | 0.5 | ◐ Một phần | Observer infra ✓; `AuctionDetailController` đã implements Observer + `setAuction()`/`update()`/`Platform.runLater` + cleanup `removeObserver`; chờ wire DB để thực sự live |
| 9  | Kiến trúc Client–Server | 0.5 | ✗ Thiếu | Hiện đang client → JDBC trực tiếp. Đề yêu cầu chỉ Server truy cập DB |
| 10 | MVC + DAO | 0.5 | ◐ Một phần | Client MVC OK; không có server, không có DAO layer |
| 11 | Maven + clean code | 0.5 | ✓ Đủ | Có Maven + Vietnamese javadoc; package `controller_DEMO` sai convention (chữ HOA + underscore) |
| 12 | Unit Test (JUnit) | 0.5 | ✗ Thiếu | Không có `src/test/java`, dù `pom.xml` có JUnit 5 |
| 13 | CI/CD (GitHub Actions) | 0.5 | ✓ Đủ | `.github/workflows/ci.yml` chạy `mvn compile/test-compile/test/package` trên JDK 25 Temurin mỗi lần push hoặc PR |

**Bắt buộc: ước tính ≈ 7.3 / 8.5**

---

## 3. Đối chiếu rubric — Mục nâng cao

*Nâng cao tối đa 1.5đ*

| #  | Tiêu chí | Điểm | Status | Ghi chú |
|----|----------|------|--------|---------|
| 14 | Auto-Bidding | 0.5 | ◐ Một phần | `AutoBidConfig` có Comparable theo thời điểm; UI có checkbox; engine tự đặt giá khi bị outbid CHƯA có |
| 15 | Anti-sniping | 0.5 | ✓ Đủ | `placeBid()` trigger `extendTime(30)` khi còn <30s; scheduler tự reschedule task đóng phiên |
| 16 | Line chart realtime | 0.5 | ✓ Đủ | `auction-detail.fxml` đã có `LineChart` (x=lượt đặt #, y=triệu VNĐ); controller wire `rebuildChartFromBids(a.getBids())` trong `applyAuctionState` → tự vẽ lại mỗi khi `Auction.notifyObservers()` |

**Nâng cao: ước tính ≈ 1.4 / 1.5**

### Tổng điểm tạm tính: **~8.6 / 10**

---

## 4. Các "thắng nhanh" (effort thấp, điểm cao)

Nếu muốn tăng điểm hiệu quả, ưu tiên theo thứ tự sau:

- ✓ **ĐÃ LÀM** — Singleton cho `DatabaseController` (~10 phút) → chuẩn rubric #3
- ✓ **ĐÃ LÀM** — Khởi tạo `ScheduledExecutorService` trong `Auction` + gọi `scheduleCloseTask()` ở constructor (~15 phút) → tự đóng phiên #5
- ✓ **ĐÃ LÀM** — Cho `AuctionDetailController` implements Observer + đăng ký vào Auction đang xem (~30 phút) → realtime UI #8
- ✓ **ĐÃ LÀM** — Trigger anti-sniping trong `placeBid()`: nếu `endTime - now < 30s` thì `extendTime(30)` (~10 phút) → #15
- ✓ **ĐÃ LÀM** — UI Seller quản lý vật phẩm: `seller-items.fxml` + `item-form.fxml` + `SellerItemsController` + `ItemFormController` (dùng Factory) → #3, #4
- ✓ **ĐÃ LÀM** — LineChart real-time trong `auction-detail.fxml` + `setupBidChart`/`addBidPointToChart`/`rebuildChartFromBids` trong `AuctionDetailController` → #16
- ✓ **ĐÃ LÀM** — UI Seller tạo phiên đấu giá: `auction-form.fxml` + `AuctionFormController` (dùng `Seller.createAuction()`, lưu `AUCTION_STORE` in-memory) → #5
- ✓ **ĐÃ LÀM** — UI Admin quản trị: `admin-dashboard.fxml` (TabPane 2 tab) + `AdminController` (đình chỉ user, đổi vai trò, huỷ phiên) + `DatabaseController.getAllUsers()` → #4
- Thêm vài file JUnit test cho `Auction.placeBid` (case hợp lệ / giá thấp / phiên đóng) (~1-2h) → #12
- ✓ **ĐÃ LÀM** — GitHub Actions workflow chạy `mvn test` (`.github/workflows/ci.yml`) → #13
- Rename `controller_DEMO` → `controller` (~5 phút) → cải thiện #11

---

## 5. Các phần "khó" cần effort lớn

- **Client–Server** (#9, #10 phần DAO): cần tách dự án thành module `server/` (REST API hoặc Socket) + `client/` (chỉ gọi API). Refactor lớn, tốn 1-2 ngày.
- **Auto-bid engine thực sự** (#14): cần class `AutoBidManager` đăng ký Observer vào Auction, dùng `PriorityQueue<AutoBidConfig>`, tự `placeBid` khi giá thay đổi, ~half-day.

---

## 6. Đề xuất hướng đi tiếp theo

Nhóm cần thống nhất một trong ba hướng:

- **Phương án A**: Bắt tay làm các "thắng nhanh" 1–4 trước (Singleton, scheduler, Observer subscribe, anti-sniping).
- **Phương án B**: Tập trung vào phần Client–Server vì đó là thiếu sót lớn nhất (0.5đ + 0.5đ + DAO).
- **Phương án C**: Lên roadmap ưu tiên + chia nhỏ task để các thành viên cùng làm song song.

---

*Báo cáo được tạo tự động từ kết quả khảo sát code — Cập nhật lần cuối: 12/05/2026 (bổ sung auction-form + admin-dashboard, Buoc-5)*
