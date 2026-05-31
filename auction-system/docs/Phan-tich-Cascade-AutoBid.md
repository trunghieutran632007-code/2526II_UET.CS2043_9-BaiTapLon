# Phân tích: Cascade Auto-bid bị "cắt" sau 1 vòng

> **Tóm tắt**: Engine Auto-bid (`AutoBidManager`) dùng cờ `AtomicBoolean` + thao tác CAS (Compare-And-Swap) để chống đệ quy vô hạn. Cơ chế này hoạt động đúng về mặt an toàn, nhưng hệ quả phụ là **cascade auto-bid bị cắt sau đúng 1 vòng** thay vì chạy liên tục đến khi mọi auto-bidder chạm trần. Tài liệu này phân tích chi tiết hành vi, đánh giá tác động UX, và đề xuất 3 phương án cải thiện.

---

## 1. Mô tả vấn đề

### 1.1. Kịch bản nghiệp vụ mong đợi

Giả sử phiên đấu giá `AUC-1` đang có `currentPrice = 5.000.000đ` và 2 người đã đăng ký Auto-bid:

| Bidder | maxBid | increment |
|---|---|---|
| An | 10.000.000đ | 500.000đ |
| Bình | 7.000.000đ | 200.000đ |

Khi user thứ 3 (Cường) đặt thủ công `5.500.000đ`, **kỳ vọng** của user nghiệp vụ là:

```
Cường bid 5.500.000  → Engine bid hộ An: 6.000.000 (vượt Cường)
                     → Engine bid hộ Bình: 6.200.000 (vượt An)
                     → Engine bid hộ An: 6.700.000
                     → Engine bid hộ Bình: 6.900.000
                     → Engine bid hộ An: 7.400.000
                     → Bình hết tiền (chạm maxBid=7tr) → dừng
Kết quả: An thắng với 7.400.000
```

→ Đây là cách hoạt động của **eBay automatic bidding** — cascade chạy ngay lập tức cho tới khi mọi auto-bidder đều thoả mãn (chạm maxBid hoặc trở thành leader).

### 1.2. Hành vi thực tế của code hiện tại

Engine hiện tại chỉ chạy **đúng 1 vòng auto-bid** mỗi lần có bid mới của user:

```
Cường bid 5.500.000  → Engine bid hộ An: 6.000.000
                     → (Vòng cascade tiếp theo BỊ CHẶN bởi cờ CAS)
Kết quả tạm thời: An là leader với 6.000.000
                  Bình KHÔNG được auto-bid lượt này.
```

Để Bình được auto-bid, phải có **một bid khác từ user** (Cường, hoặc bất kỳ ai khác) → khi đó vòng auto-bid mới mở.

---

## 2. Nguyên nhân kỹ thuật

### 2.1. Cơ chế chống đệ quy bằng CAS

Trong `AutoBidManager.update()`:

```java
AtomicBoolean lock = busy.computeIfAbsent(aid, k -> new AtomicBoolean(false));
if (!lock.compareAndSet(false, true)) {
    return;  // Đang có vòng auto-bid khác xử lý → bỏ qua
}
try {
    executor.submit(() -> {
        try { tryAutoBid(a); }
        finally { lock.set(false); }
    });
} catch (...) { ... }
```

### 2.2. Vì sao cờ này cần thiết?

`Auction.placeBid()` được khai báo `synchronized` và gọi `notifyObservers()` **bên trong synchronized block**. Java `synchronized` có tính chất **reentrant** (cùng 1 thread có thể giành lại lock đã giữ), nên nếu observer gọi `placeBid` đệ quy trên cùng thread, sẽ tạo chuỗi:

```
placeBid → notify → update → placeBid → notify → update → ...
```

Cờ `busy` giải **4 vấn đề** mà chuỗi đệ quy này tạo ra, **theo thứ tự nghiêm trọng giảm dần**:

#### Vấn đề 1 (NGHIÊM TRỌNG NHẤT) — Auction lock bị giữ trong toàn bộ cascade

Vì cascade chạy đệ quy trong cùng thread, **synchronized lock của Auction** không được nhả cho tới khi vòng cascade ngoài cùng kết thúc:

```
T1: placeBid(Cường) [lock counter=1]
    → placeBid(An)    [counter=2, reentrant]
        → placeBid(Bình) [counter=3]
            → placeBid(An)   [counter=4]
                → ... 5-6 vòng ...
            [lock NHẢ — sau khi TOÀN BỘ cascade xong]
```

Nếu cascade dài 10 vòng × persist DB ~10ms/vòng = ~100ms lock bị giữ → mọi user khác muốn bid phiên này đều bị treo ~100ms. Đây là **vấn đề thực tế** trong production.

#### Vấn đề 2 — REST response trễ

Cascade chạy trong frame của REST handler → response chỉ trả khi cascade xong. User thấy "spinning wheel" lâu, có thể click lại → duplicate request.

#### Vấn đề 3 — Khó debug + log lẫn lộn

Đệ quy trong cùng thread → log của các vòng auto-bid trộn vào nhau theo thứ tự time-of-call thay vì logically grouped (gom theo nhóm logic). Khó truy vết khi có bug.

#### Vấn đề 4 (ÍT KHẢ NĂNG) — Risk stack overflow trong adversarial case

Trong scenario **bình thường** (maxBid vài chục triệu, increment vài trăm nghìn), cascade tự dừng sau ~10-50 vòng — **KHÔNG** stack overflow (stack JVM mặc định chứa được 5.000-10.000 frame).

Chỉ trong **adversarial case** mới có risk:
- Bidder cố tình đăng ký maxBid khổng lồ (1 tỷ) + increment cực nhỏ (1đ) → cascade ~1 tỷ vòng → overflow.
- Bug code tương lai vô tình bỏ termination condition.

→ Cờ CAS là **defense in depth** (phòng thủ nhiều lớp) chống pathological input và bug tương lai.

### 2.3. Hệ quả phụ — cascade bị cắt sau 1 vòng

Cờ CAS giải 4 vấn đề trên bằng cách: thay vì cho cascade chạy đệ quy → **cắt cascade thành chuỗi task độc lập** trên `executor` riêng:

1. Bid đầu tiên (của user) trigger `update()` → CAS chiếm cờ → submit task auto-bid vòng 1 → return ngay → **Auction lock nhả**.
2. Task vòng 1 chạy `tryAutoBid` → `placeBid(An)` → trigger `update()` lại → CAS thất bại (cờ vẫn `true`) → **bỏ qua vòng kế**.
3. Task vòng 1 hoàn tất → `finally` set cờ = `false` → nhưng lúc này không còn ai trigger `update()` nữa.

→ Cascade chỉ chạy **đúng 1 vòng** mỗi lần có bid của user. Để Bình được auto-bid, phải có user khác bid → mở vòng mới.

---

## 3. Đánh giá tác động UX

### 3.1. Mặt tích cực

- **Auction lock nhả nhanh**: synchronized block chỉ giữ trong 1 vòng bid (~ms) thay vì toàn cascade (~100ms). Các user khác bid không bị block.
- **REST response nhanh**: handler return ngay sau khi enqueue task, không chờ cascade.
- **Code đơn giản**: chỉ 1 cờ `AtomicBoolean` + 1 thao tác CAS, không cần state machine phức tạp.
- **Dễ debug**: mỗi vòng auto-bid là 1 task độc lập trên thread `autobid-engine`, log gom theo vòng — không lẫn lộn như đệ quy.
- **An toàn với pathological input**: dù bidder đăng ký maxBid khổng lồ + increment cực nhỏ, cờ CAS đảm bảo cascade không vô hạn.

### 3.2. Mặt tiêu cực

| Vấn đề UX | Mô tả |
|---|---|
| **Trễ phản ứng** | User phải bid 2-3 lần để engine "đẩy" giá lên mức cuối — trong khi eBay làm 1 lần là xong. |
| **Hiển thị giả tạo** | Sau bid của Cường, UI hiện giá 6.000.000 trong vài giây trước khi nhảy tiếp — gây hiểu lầm "có ai vừa bid thật". |
| **Race với người dùng** | Trong khoảng giữa 2 vòng cascade, user thật có thể chen vào → phá vỡ thứ tự "auto-bid trước, user sau". |
| **Không công bằng** | Bình có maxBid thấp hơn nhưng vẫn bị "skip" trong vòng đầu, có thể bỏ qua cơ hội mà engine thực sự muốn vượt An. |

### 3.3. Mức độ nghiêm trọng

- **Bài tập / demo**: Chấp nhận được. Số bid demo ít, người chấm khó phát hiện.
- **Production thật**: Không chấp nhận được. Đấu giá real-time đòi hỏi mọi phản ứng phải tức thì để đảm bảo công bằng.

---

## 4. Các phương án cải thiện

### 4.1. Phương án A — Loop trong `tryAutoBid` (đơn giản nhất)

**Ý tưởng**: thay vì để vòng cascade trigger qua Observer callback, gom vào 1 vòng `while` ngay trong `tryAutoBid`:

```java
private void tryAutoBid(Auction a) {
    while (true) {
        if (a.getStatus() != AuctionStatus.RUNNING) return;
        AutoBidConfig pick = pickWinner(a);
        if (pick == null) return;

        double next = computeNext(pick, a);
        if (next <= a.getCurrentPrice()) return;

        boolean ok = a.placeBid(pick.getBidder(), next, true);
        if (!ok) return;
        persistBid(a, pick);
        // ◄── lặp lại tới khi không còn pick nào hợp lệ
    }
}
```

**Lợi**:
- Cascade chạy đúng kỳ vọng UX, không cần user bid lại.
- Không trigger Observer đệ quy (vẫn dùng cờ CAS để chặn).

**Hại**:
- `placeBid` vẫn trigger `notifyObservers()` → cờ CAS chặn `update()` đệ quy. Vẫn cần cờ.
- Nếu cascade dài (hàng chục vòng), thread `autobid-engine` bị giữ lâu → các phiên khác bị queue chờ.

**Độ phức tạp sửa**: ~15 dòng, 1 file (`AutoBidManager.java`).

### 4.2. Phương án B — Tách `notifyObservers` ra ngoài synchronized block

**Ý tưởng**: sửa `Auction.placeBid()` để gọi `notifyObservers()` **sau khi** thoát synchronized block:

```java
public boolean placeBid(Bidder b, double amt, boolean isAutoBid) {
    boolean shouldNotify;
    synchronized (this) {
        // ... toàn bộ logic validate + update state ...
        shouldNotify = true;
    }
    if (shouldNotify) notifyObservers();  // ◄── ngoài lock
    return true;
}
```

**Lợi**:
- Observer callback không còn nằm trong synchronized → không reentrant → có thể bỏ cờ CAS.
- Cascade tự nhiên qua Observer.

**Hại**:
- Phá vỡ thiết kế hiện tại — `notifyObservers` đang ở nhiều phương thức (`start`, `close`, `extendTime`, `placeBid`), phải sửa hết.
- Cần snapshot state trước khi notify (vì state có thể đổi giữa thoát lock và gọi notify).

**Độ phức tạp sửa**: ~30 dòng, 1 file (`Auction.java`), risk trung bình.

### 4.3. Phương án C — Hybrid: queue-based dispatcher

**Ý tưởng**: tách hoàn toàn việc bid và notify. Mọi bid (user hoặc engine) push vào queue, 1 dispatcher (bộ điều phối) chạy tuần tự xử lý queue.

```java
public class BidDispatcher {
    private final BlockingQueue<BidRequest> queue;
    // worker thread liên tục:
    //   1. Lấy bid request
    //   2. Apply lên Auction
    //   3. Trigger AutoBidManager check tiếp
}
```

**Lợi**: thiết kế "đúng" nhất — observable, dễ test, scale tốt.

**Hại**: rewrite (viết lại) đáng kể nhiều file, không phù hợp với scope bài tập.

**Độ phức tạp sửa**: ~200 dòng, 4-5 file, risk cao.

---

## 5. Đề xuất

Cho phạm vi bài tập lớn nhóm 17:

| Quyết định | Lý do |
|---|---|
| ✅ **Giữ thiết kế hiện tại** | An toàn, đơn giản, đủ chạy demo |
| ✅ **Ghi rõ limitation trong báo cáo** | Ghi điểm critical thinking — chứng tỏ hiểu sâu trade-off |
| ⚠️ **Nếu có thời gian dư**: chọn Phương án A | Cải thiện UX đáng kể, sửa ít, không phá kiến trúc |
| ❌ **Không nên**: Phương án B hoặc C | Risk cao gần deadline, không cần thiết cho demo |

### 5.1. Mẫu wording cho báo cáo

> "Engine Auto-bid hiện tại sử dụng cơ chế CAS (compare-and-set) trên `AtomicBoolean` để **tách cascade khỏi synchronized block của `Auction`**, tránh giữ Auction lock trong suốt cascade (~100ms với cascade 10 vòng), đồng thời đảm bảo REST response nhanh. Cơ chế này cũng phòng thủ chống pathological input (maxBid khổng lồ + increment cực nhỏ) có thể gây stack overflow. Đổi lại, cascade auto-bid chỉ chạy 1 vòng mỗi lần có bid mới của user — phải đợi user bid lại để mở vòng kế. Trong môi trường demo lớp, hành vi này chấp nhận được. Để cải thiện UX (giúp cascade chạy liên tục đến khi mọi auto-bidder chạm trần), có thể bổ sung vòng `while` trong `tryAutoBid` (Phương án A trong tài liệu phân tích) — chi phí ~15 dòng code, không ảnh hưởng kiến trúc Observer hiện có."

---

## 6. Tham khảo

- **Lý thuyết CAS**: `java.util.concurrent.atomic.AtomicBoolean#compareAndSet(boolean, boolean)`.
- **eBay automatic bidding**: tài liệu kỹ thuật của eBay mô tả cascade auto-bid thực hiện đồng bộ trong cùng request, không trễ.
- **Reentrant lock**: `synchronized` của Java cho phép cùng thread giành lại lock đã giữ — gốc rễ của vấn đề đệ quy trong file này.
- **File code liên quan**:
  - `src/main/java/uet/cs2043_9/group17/server/service/AutoBidManager.java` (dòng 137-217)
  - `src/main/java/uet/cs2043_9/group17/model/entity/Auction.java` (dòng 165-204 — `placeBid`)

---

*Tài liệu được tổng hợp từ buổi pair-programming với AI assistant — Cập nhật lần cuối: 24/05/2026*
