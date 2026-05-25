# 2526II_UET.CS2043_9-BaiTapLon
| Mã sinh viên | Họ và tên |
| :--- | :--- |
|25021769 | Trần Trung Hiếu  - Nhóm trưởng|
|25021720 | Tô Hải Đăng|
|25021762 | Nguyễn Mậu Hiếu|
|25021776 | Nguyễn Tiến Hoàng|


| Vai trò | Số lượng | Nhiệm vụ chính |
| :--- | :----: | ---: |
| Backend & Database | 2 người | Quản lý logic Server, cấu trúc CSDL, API/Socket, xử lý đồng thời và thuật toán nâng cao. |
| Frontend & Client | 2 người | Xây dựng GUI JavaFX, tích hợp FXML, biểu đồ realtime và giao tiếp với Server |

Class Diagram: https://trunghieutran632007-code.github.io/ClassDiagram/

---

## Hướng dẫn chạy dự án

### 1. Yêu cầu môi trường

| Thành phần | Phiên bản tối thiểu | Ghi chú |
| :--- | :--- | :--- |
| **Java JDK** | 17+ | Project dùng JavaFX trên Java 17. Kiểm tra: `java -version` |
| **Maven** | 3.6+ | Build & quản lý dependency. Kiểm tra: `mvn -version` |
| **MySQL** | 8.0+ | Chạy ở `localhost:3306`. Xem `auction-system/docs/` để biết schema |
| **Bash** | — | macOS/Linux có sẵn. **Windows phải cài [Git for Windows](https://git-scm.com/download/win)** để có Git Bash |

### 2. Cách chạy (chỉ 2 lệnh)

Mở **2 cửa sổ terminal** (trên Windows: Git Bash, KHÔNG dùng PowerShell/cmd):

```bash
# Cửa sổ 1: chạy server (REST API ở port 7070, WebSocket ở 7071)
cd auction-system
./run-server.sh

# Cửa sổ 2: chạy 2 client cùng lúc (mỗi client mở 1 cửa sổ JavaFX riêng)
cd auction-system
./run-clients.sh 2     # hoặc 3, 4... tối đa 10

# Nếu chỉ muốn 1 client:
./run-client.sh
```

Lần chạy đầu Maven sẽ download dependency (~1-2 phút). Các lần sau nhanh hơn nhiều.

### 3. Hỗ trợ OS

| OS | Cách dùng | Trạng thái |
| :--- | :--- | :---: |
| **macOS** | Terminal.app | ✅ Native |
| **Linux desktop** (Ubuntu/Fedora/...) | gnome-terminal / konsole / xterm | ✅ |
| **Windows + Git Bash** | Mở Git Bash → chạy `./run-*.sh` | ✅ |
| **Windows + WSL** | Cần X server để hiện JavaFX GUI | ⚠️ Không khuyến nghị |
| **Windows + PowerShell/cmd thuần** | Không có bash | ❌ Cài Git Bash trước |

### 4. Troubleshoot thường gặp

**`'mvn' is not recognized` / `mvn: command not found`** — chưa cài Maven hoặc chưa thêm vào PATH. Tải [Maven](https://maven.apache.org/download.cgi) và thêm `MAVEN_HOME/bin` vào PATH.

**`Error: JavaFX runtime components are missing`** — chạy nhầm `Main` thay vì `Launcher`. Script đã gọi đúng `uet.cs2043_9.group17.Launcher` — nếu vẫn lỗi thì kiểm tra Java đang dùng có phải Java 17+ không (`java -version`).

**`Communications link failure` / `Access denied for user`** — MySQL chưa chạy hoặc sai user/password. Khởi động MySQL service và kiểm tra config trong `auction-system/src/main/resources/`.

**`Address already in use: 7070` (hoặc 7071)** — port đã bị chiếm. Tìm process đang dùng và tắt:
- macOS/Linux: `lsof -i :7070`
- Windows (Git Bash): `netstat -ano | grep 7070`

**Bash báo `bad interpreter: No such file or directory`** — file `.sh` bị CRLF. Đã có cơ chế self-heal trong script tự fix lần chạy đầu; nếu vẫn lỗi, chạy thủ công:
```bash
sed -i 's/\r$//' auction-system/run-*.sh
```

### 5. Tài liệu nội bộ

- `auction-system/docs/` — các tài liệu phân tích & báo cáo từng bước thiết kế
- Class Diagram (link ở đầu file này)

