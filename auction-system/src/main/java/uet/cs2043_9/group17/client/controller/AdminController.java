package uet.cs2043_9.group17.client.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import uet.cs2043_9.group17.client.net.ApiClient;
import uet.cs2043_9.group17.model.entity.Admin;
import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;
import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

/**
 * Lớp điều khiển giao diện trang quản trị (Admin Dashboard).
 * <p>
 * Cung cấp hai nhóm chức năng chính cho Admin:
 * </p>
 * <ul>
 *   <li><b>Quản lý người dùng</b>: liệt kê tất cả tài khoản, đình chỉ /
 *       gỡ đình chỉ, đổi vai trò.</li>
 *   <li><b>Quản lý phiên đấu giá</b>: liệt kê các phiên do Seller tạo,
 *       can thiệp huỷ phiên khi cần (vi phạm, gian lận, ...).</li>
 * </ul>
 * <p>
 * Đình chỉ tài khoản được lưu trực tiếp trong DB (cột {@code users.suspended})
 * qua endpoint {@code POST /admin/users/{id}/suspend}. Trạng thái này được
 * server check khi đăng nhập ({@code AuthApi.login}) và khi đặt giá
 * ({@code BidApi.placeBid}).
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class AdminController implements Initializable {

    /** Constructor mặc định — JavaFX gọi qua reflection khi load FXML, không truyền tham số. */
    public AdminController() { }

    /** Label hiển thị lời chào kèm tên admin (vd "Xin chào, root [ADMIN]"). */
    @FXML private Label lblWelcome;
    /** Label trạng thái ở footer — dùng để báo lỗi/tiến trình cho người dùng. */
    @FXML private Label lblStatus;

    // ===== Tab Users =====

    /** Ô tìm kiếm theo username/email trong tab Quản lý người dùng. */
    @FXML private TextField txtSearchUser;
    /** Bảng liệt kê toàn bộ user trong hệ thống. */
    @FXML private TableView<UserRow> tableUsers;
    /** Cột hiển thị id rút gọn (8 ký tự đầu). */
    @FXML private TableColumn<UserRow, String> colUserId;
    /** Cột hiển thị username. */
    @FXML private TableColumn<UserRow, String> colUserName;
    /** Cột hiển thị email. */
    @FXML private TableColumn<UserRow, String> colUserEmail;
    /** Cột hiển thị role (ADMIN/SELLER/BIDDER). */
    @FXML private TableColumn<UserRow, String> colUserRole;
    /** Cột trạng thái: "Đã đình chỉ" / "Hoạt động". */
    @FXML private TableColumn<UserRow, String> colUserStatus;
    /** Cột chứa nút thao tác: Đình chỉ + Đổi vai trò. */
    @FXML private TableColumn<UserRow, String> colUserAction;

    // ===== Tab Auctions =====

    /** Bảng liệt kê toàn bộ phiên đấu giá trong hệ thống. */
    @FXML private TableView<AuctionRow> tableAuctions;
    /** Cột id phiên (rút gọn). */
    @FXML private TableColumn<AuctionRow, String> colAucId;
    /** Cột tên vật phẩm. */
    @FXML private TableColumn<AuctionRow, String> colAucItem;
    /** Cột tên người bán. */
    @FXML private TableColumn<AuctionRow, String> colAucSeller;
    /** Cột giá hiện tại (đã format VNĐ). */
    @FXML private TableColumn<AuctionRow, String> colAucPrice;
    /** Cột trạng thái phiên (OPEN/RUNNING/FINISHED/CANCELED/PAID). */
    @FXML private TableColumn<AuctionRow, String> colAucStatus;
    /** Cột thời điểm đóng phiên (format dd/MM/yyyy HH:mm). */
    @FXML private TableColumn<AuctionRow, String> colAucEndTime;
    /** Cột chứa nút "Huỷ phiên" — chỉ enabled khi phiên còn OPEN/RUNNING. */
    @FXML private TableColumn<AuctionRow, String> colAucAction;

    /** User đang đăng nhập (set bởi {@link #setCurrentUser}); phải có role ADMIN. */
    private User currentUser;
    /** Tham chiếu Admin để gọi method nghiệp vụ trên entity; {@code null} nếu currentUser không phải Admin instance. */
    private Admin adminProxy;
    /** Backing list cho {@link #tableUsers}, được {@link #loadUsers()} đẩy dữ liệu vào. */
    private final ObservableList<UserRow> userRows = FXCollections.observableArrayList();
    /** Backing list cho {@link #tableAuctions}, được {@link #loadAuctions()} đẩy dữ liệu vào. */
    private final ObservableList<AuctionRow> auctionRows = FXCollections.observableArrayList();
    /** Formatter dùng chung khi hiển thị thời gian đóng phiên. */
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Khởi tạo cấu trúc bảng cho hai tab Quản lý người dùng và Quản lý phiên
     * ngay sau khi FXML được nạp.
     * <p>
     * Dữ liệu thực tế chỉ được nạp sau khi {@link #setCurrentUser(User)} được
     * gọi (cần biết admin đăng nhập để xác định quyền hiển thị nút).
     * </p>
     *
     * @param url đường dẫn tài nguyên FXML
     * @param rb  gói tài nguyên ngôn ngữ
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        setupUserTable();
        setupAuctionTable();
    }

    /**
     * Thiết lập admin đang đăng nhập sau khi điều hướng từ màn hình chính.
     *
     * @param user người dùng hiện tại (phải có role ADMIN)
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        if (user instanceof Admin a) {
            this.adminProxy = a;
        }
        lblWelcome.setText("Xin chào, " + user.getUsername() + "  [ADMIN]");
        loadUsers();
        loadAuctions();
    }

    // ============================================================
    //   USER TAB
    // ============================================================

    /**
     * Cấu hình cellValueFactory cho từng cột của {@link #tableUsers} và lắp
     * cellFactory chứa 2 nút (Đình chỉ / Đổi vai trò) cho cột action.
     * <p>
     * Chỉ chạy 1 lần ở {@link #initialize}. Hai nút tự disable nếu hàng là
     * chính admin đang đăng nhập (tránh tự khoá mình) hoặc nếu user kia là
     * ADMIN (không cho UI tạo thêm admin từ đây vì rủi ro).
     * </p>
     */
    private void setupUserTable() {
        colUserId    .setCellValueFactory(d -> new SimpleStringProperty(shortId(d.getValue().id())));
        colUserName  .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().username()));
        colUserEmail .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().email()));
        colUserRole  .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().role()));
        colUserStatus.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().suspended() ? "Đã đình chỉ" : "Hoạt động"));

        colUserAction.setCellFactory(col -> new TableCell<>() {
            private final Button btnSuspend = new Button("Đình chỉ");
            private final Button btnSwitchRole = new Button("Đổi vai trò");
            private final HBox box = new HBox(6, btnSuspend, btnSwitchRole);
            {
                btnSuspend.setStyle("-fx-background-color: #c0392b; -fx-text-fill: white;" +
                        "-fx-cursor: hand; -fx-font-size: 11px; -fx-background-radius: 3;");
                btnSwitchRole.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;" +
                        "-fx-cursor: hand; -fx-font-size: 11px; -fx-background-radius: 3;");
                btnSuspend.setOnAction(e -> handleToggleSuspend(getTableView().getItems().get(getIndex())));
                btnSwitchRole.setOnAction(e -> handleSwitchUserRole(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                    return;
                }
                UserRow row = getTableView().getItems().get(getIndex());

                // Không cho phép Admin tự đình chỉ / đổi vai trò chính mình
                boolean isSelf = currentUser != null && currentUser.getId().equals(row.id());
                btnSuspend.setDisable(isSelf);
                btnSwitchRole.setDisable(isSelf || "ADMIN".equals(row.role()));

                btnSuspend.setText(row.suspended() ? "Bỏ đình chỉ" : "Đình chỉ");
                setGraphic(box);
            }
        });

        tableUsers.setItems(userRows);
    }

    /**
     * Gọi {@code GET /admin/users} và đổ kết quả vào {@link #userRows}.
     * <p>
     * Cập nhật {@link #lblStatus} với số bản ghi tải được hoặc message lỗi.
     * Được gọi sau {@link #setCurrentUser} và mỗi khi user nhấn "Làm mới".
     * </p>
     */
    private void loadUsers() {
        userRows.clear();
        try {
            List<Dto.UserDto> dtos = ApiClient.getInstance().listUsers();
            for (Dto.UserDto d : dtos) {
                userRows.add(new UserRow(
                        d.id(),
                        d.username(),
                        d.email(),
                        d.role(),
                        d.suspended()
                ));
            }
            lblStatus.setText("Đã tải " + userRows.size() + " tài khoản");
        } catch (ApiClient.ApiException e) {
            lblStatus.setText("Không tải được danh sách user: " + e.getMessage());
        }
    }

    /**
     * Lọc {@link #tableUsers} theo nội dung trong {@link #txtSearchUser}.
     * <p>
     * Khớp không phân biệt hoa-thường trên cả username và email. Nếu ô tìm
     * kiếm trống, hiển thị lại toàn bộ danh sách.
     * </p>
     * <p>
     * Filter chạy hoàn toàn client-side trên {@link #userRows} đã cache, không
     * gọi lại API — phù hợp vì số user thường nhỏ và muốn UX nhanh.
     * </p>
     */
    @FXML
    private void handleSearchUser() {
        String keyword = txtSearchUser.getText().trim().toLowerCase();
        if (keyword.isEmpty()) {
            tableUsers.setItems(userRows);
            lblStatus.setText("Hiển thị tất cả " + userRows.size() + " tài khoản");
            return;
        }
        ObservableList<UserRow> filtered = userRows.filtered(r ->
                r.username().toLowerCase().contains(keyword)
                        || r.email().toLowerCase().contains(keyword));
        tableUsers.setItems(filtered);
        lblStatus.setText("Tìm thấy " + filtered.size() + " kết quả");
    }

    /**
     * Xoá ô tìm kiếm và load lại toàn bộ user từ server.
     * <p>
     * Dùng khi user nghi ngờ dữ liệu cached đã cũ (vd vừa có người đăng ký mới
     * từ máy khác). Khác với {@link #handleSearchUser()} chỉ lọc client-side,
     * method này thực sự gọi lại API.
     * </p>
     */
    @FXML
    private void handleRefreshUsers() {
        txtSearchUser.clear();
        loadUsers();
    }

    /**
     * Toggle trạng thái đình chỉ của một user (đình chỉ ↔ gỡ đình chỉ).
     * <p>
     * Hiển thị dialog xác nhận, gọi {@code POST /admin/users/{id}/suspend} qua
     * {@link ApiClient#setUserSuspended}, sau đó {@link #loadUsers()} để
     * refresh bảng. Trạng thái mới persist xuống DB và sẽ được server check
     * khi user đăng nhập / đặt giá.
     * </p>
     *
     * @param row hàng tương ứng với user cần thao tác
     */
    private void handleToggleSuspend(UserRow row) {
        boolean willSuspend = !row.suspended();
        String action = willSuspend ? "đình chỉ" : "gỡ đình chỉ cho";

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận");
        confirm.setHeaderText("Bạn có chắc muốn " + action + " tài khoản này?");
        confirm.setContentText(row.username() + " (" + row.email() + ")");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) return;

        boolean ok = ApiClient.getInstance().setUserSuspended(row.id(), willSuspend);
        if (!ok) {
            lblStatus.setText("Không " + action + " được " + row.username());
            return;
        }
        // Giữ contract OOP — gọi method nghiệp vụ trên Admin entity (chỉ log)
        if (willSuspend && adminProxy != null) {
            adminProxy.suspend(rebuildUserStub(row));
        }
        lblStatus.setText("Đã " + action + " " + row.username());
        loadUsers();
    }

    /**
     * Toggle role giữa BIDDER và SELLER cho một user.
     * <p>
     * UI cố ý không cho phép set ADMIN từ đây — tránh rủi ro elevate role
     * không kiểm soát. Nút này cũng tự disable cho hàng ADMIN. Sau khi gọi
     * {@code POST /admin/users/{id}/role}, load lại bảng để hiển thị role mới.
     * </p>
     *
     * @param row hàng tương ứng với user cần đổi role
     */
    private void handleSwitchUserRole(UserRow row) {
        // Toggle giữa BIDDER và SELLER (không cho phép set ADMIN từ UI vì rủi ro)
        String newRole = "BIDDER".equals(row.role()) ? "SELLER" : "BIDDER";

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Đổi vai trò");
        confirm.setHeaderText("Đổi vai trò của " + row.username() + " thành " + newRole + "?");
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) return;

        boolean ok = ApiClient.getInstance().updateRole(row.id(), newRole);
        lblStatus.setText(ok
                ? "Đã đổi vai trò " + row.username() + " → " + newRole
                : "Đổi vai trò thất bại.");
        loadUsers();
    }

    /**
     * Tạo một stub User tối thiểu để truyền vào {@link Admin#suspend(User)},
     * tránh phải query DB lần nữa khi chỉ cần in log.
     *
     * @param row dữ liệu hàng trong bảng user
     * @return một {@code Bidder} chỉ có các trường định danh, password rỗng
     */
    private User rebuildUserStub(UserRow row) {
        return new uet.cs2043_9.group17.model.entity.Bidder(
                row.id(), null, row.username(), row.email(), "", row.role());
    }

    // ============================================================
    //   AUCTION TAB
    // ============================================================

    /**
     * Cấu hình các cột của {@link #tableAuctions} và lắp nút "Huỷ phiên"
     * vào cột action.
     * <p>
     * Nút "Huỷ phiên" tự disable cho các phiên đã kết thúc (FINISHED /
     * CANCELED / PAID) — chỉ cho phép can thiệp khi phiên còn OPEN/RUNNING.
     * </p>
     */
    private void setupAuctionTable() {
        colAucId      .setCellValueFactory(d -> new SimpleStringProperty(shortId(d.getValue().auctionId())));
        colAucItem    .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().itemName()));
        colAucSeller  .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().sellerName()));
        colAucPrice   .setCellValueFactory(d -> new SimpleStringProperty(
                String.format("%,.0f VNĐ", d.getValue().currentPrice())));
        colAucStatus  .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().status().name()));
        colAucEndTime .setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().endTime() == null ? "—" : d.getValue().endTime().format(FMT)));

        colAucAction.setCellFactory(col -> new TableCell<>() {
            private final Button btnCancel = new Button("Huỷ phiên");
            {
                btnCancel.setStyle("-fx-background-color: #c0392b; -fx-text-fill: white;" +
                        "-fx-cursor: hand; -fx-font-size: 11px; -fx-background-radius: 3;");
                btnCancel.setOnAction(e -> handleCancelAuction(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                    return;
                }
                AuctionRow row = getTableView().getItems().get(getIndex());
                // Chỉ huỷ được phiên còn OPEN hoặc RUNNING
                btnCancel.setDisable(row.status() != AuctionStatus.OPEN
                        && row.status() != AuctionStatus.RUNNING);
                setGraphic(btnCancel);
            }
        });

        tableAuctions.setItems(auctionRows);
    }

    /**
     * Gọi {@code GET /auctions} và đổ kết quả vào {@link #auctionRows}.
     * <p>
     * Mỗi DTO được wrap kèm một {@link Auction} "shell" tối thiểu — chỉ để giữ
     * tham chiếu cho {@link AuctionRow#auction()} dùng khi cần gọi method
     * nghiệp vụ trên entity (vd {@link Admin#cancelAuction}). Server side
     * mới là nơi giữ Auction thật sự thông qua {@code AuctionRegistry}.
     * </p>
     */
    private void loadAuctions() {
        auctionRows.clear();
        try {
            var dtos = ApiClient.getInstance().listAuctions();
            for (Dto.AuctionSummaryDto d : dtos) {
                // Tạo Auction tối thiểu chỉ để giữ tham chiếu cho row.auction() — Admin cancel
                // dùng REST (closeAuction) để persist; field item/seller chỉ cần tên hiển thị.
                Auction shell = new Auction(
                        d.auctionId(), d.currentPrice(), 0.0,
                        d.startTime() == null ? java.time.LocalDateTime.now().minusHours(1) : d.startTime(),
                        d.endTime() == null   ? java.time.LocalDateTime.now().plusHours(1)  : d.endTime());
                if (d.status() != null) shell.setStatus(d.status());

                auctionRows.add(new AuctionRow(
                        d.auctionId(),
                        d.itemName() == null ? "(chưa gán)" : d.itemName(),
                        d.sellerUsername() == null ? "—" : d.sellerUsername(),
                        d.currentPrice(),
                        d.status() == null ? AuctionStatus.OPEN : d.status(),
                        d.endTime(),
                        shell
                ));
            }
        } catch (uet.cs2043_9.group17.client.net.ApiClient.ApiException e) {
            lblStatus.setText("Không tải được danh sách phiên: " + e.getMessage());
        }
    }

    /**
     * Tải lại danh sách phiên đấu giá từ server.
     * <p>
     * Hữu ích khi có phiên mới được tạo từ máy khác, hoặc sau khi vài phiên
     * tự đóng do hết giờ và admin muốn thấy trạng thái mới nhất.
     * </p>
     */
    @FXML
    private void handleRefreshAuctions() {
        loadAuctions();
        lblStatus.setText("Đã làm mới danh sách phiên đấu giá");
    }

    /**
     * Huỷ một phiên đấu giá thông qua endpoint Admin riêng.
     * <p>
     * Gọi {@code POST /auctions/{id}/cancel} — server-side sẽ chạy
     * {@code Auction.forceCancel()} luôn ép status CANCELED bất kể đã có
     * winner hay chưa, persist DB và broadcast qua socket. Khác với
     * {@code /close} có thể chốt FINISHED nếu giá đạt reserve.
     * </p>
     * <p>
     * Sau khi REST thành công, gọi {@link Admin#cancelAuction} trên entity để
     * giữ contract OOP (chỉ để log/audit, không ảnh hưởng nghiệp vụ).
     * </p>
     *
     * @param row hàng tương ứng với phiên cần huỷ
     */
    private void handleCancelAuction(AuctionRow row) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận huỷ phiên");
        confirm.setHeaderText("Huỷ phiên đấu giá " + shortId(row.auctionId()) + "?");
        confirm.setContentText("Vật phẩm: " + row.itemName() + "\nHành động này không thể hoàn tác.");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) return;

        // Gọi REST POST /auctions/{id}/cancel — endpoint Admin riêng, server gọi
        // Auction.forceCancel() ép status = CANCELED bất kể đã có winner hay chưa,
        // persist xuống DB và broadcast qua socket. Khác với /close (có thể chốt
        // FINISHED nếu giá đã đạt reserve).
        try {
            ApiClient.getInstance().cancelAuction(row.auctionId());
        } catch (ApiClient.ApiException e) {
            lblStatus.setText("Không huỷ được phiên: " + e.getMessage());
            return;
        }

        // Vẫn gọi method nghiệp vụ trên Admin entity để giữ contract OOP
        if (adminProxy != null) {
            row.auction().setStatus(AuctionStatus.CANCELED);
            adminProxy.cancelAuction(row.auction());
        }
        lblStatus.setText("Đã huỷ phiên: " + shortId(row.auctionId()));
        loadAuctions();
    }

    // ============================================================
    //   NAVIGATION
    // ============================================================

    /**
     * Điều hướng về màn hình chính ({@code main.fxml}).
     * <p>
     * Giữ nguyên Stage hiện tại — tái sử dụng cửa sổ thay vì mở mới, tránh
     * chớp đen khi chuyển scene. Nếu đang ở fullscreen/maximize, chỉ đổi root
     * để không lay layout window.
     * </p>
     */
    @FXML
    private void handleBack() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
            Parent root = loader.load();

            MainController main = loader.getController();
            main.setCurrentUser(currentUser);

            Stage stage = (Stage) tableUsers.getScene().getWindow();
            stage.setTitle("Auction System");

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblStatus.setText("Không quay lại được: " + e.getMessage());
        }
    }

    /**
     * Đăng xuất — quay về màn hình login.
     * <p>
     * Tắt fullscreen/maximize trước khi đổi scene để cửa sổ login (cố định
     * kích thước) không bị stretch lệ. Lưu ý: phương thức này chưa gọi
     * {@code ApiClient.logout()} — token vẫn còn ở server cho tới khi hết
     * hạn; có thể bổ sung sau.
     * </p>
     *
     * @throws IOException nếu không load được {@code login.fxml}
     */
    @FXML
    private void handleLogout() throws IOException {
        Parent root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
        Stage stage = (Stage) tableUsers.getScene().getWindow();
        if (stage.isFullScreen())  stage.setFullScreen(false);
        if (stage.isMaximized())   stage.setMaximized(false);
        stage.setScene(new Scene(root));
        stage.setTitle("Auction System - Đăng nhập");
        stage.setResizable(false);
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    /**
     * Cắt UUID thành 8 ký tự đầu cho gọn khi hiển thị trong bảng.
     * <p>
     * UUID đầy đủ (36 ký tự) quá dài, khó scan bằng mắt; 8 ký tự đầu vẫn đủ
     * unique trong phạm vi hiển thị của một admin.
     * </p>
     *
     * @param id chuỗi id gốc; có thể {@code null}
     * @return chuỗi rút gọn, hoặc {@code ""} nếu input null
     */
    private String shortId(String id) {
        return id == null ? "" : (id.length() > 8 ? id.substring(0, 8) : id);
    }

    // ============================================================
    //   ROW RECORDS
    // ============================================================

    /**
     * Bản ghi một dòng trong bảng quản lý người dùng.
     *
     * @param id        UUID user — dùng làm khoá khi gọi API thao tác
     * @param username  tên đăng nhập, hiển thị + làm key tìm kiếm
     * @param email     địa chỉ email, hiển thị + làm key tìm kiếm
     * @param role      vai trò ADMIN/SELLER/BIDDER — quyết định nút action có disable không
     * @param suspended {@code true} nếu user đang bị đình chỉ
     */
    public record UserRow(
            String id,
            String username,
            String email,
            String role,
            boolean suspended
    ) {}

    /**
     * Bản ghi một dòng trong bảng quản lý phiên đấu giá.
     * Giữ tham chiếu tới đối tượng {@link Auction} gốc để có thể cập nhật trạng thái khi huỷ.
     *
     * @param auctionId    UUID phiên
     * @param itemName     tên vật phẩm (đã fallback "(chưa gán)" nếu null)
     * @param sellerName   username người bán (đã fallback "—" nếu null)
     * @param currentPrice giá hiện tại, dùng để format hiển thị VNĐ
     * @param status       trạng thái phiên — quyết định nút "Huỷ phiên" có enable không
     * @param endTime      thời điểm đóng phiên; có thể {@code null}
     * @param auction      tham chiếu Auction shell, để gọi method nghiệp vụ trên entity sau khi huỷ thành công
     */
    public record AuctionRow(
            String auctionId,
            String itemName,
            String sellerName,
            double currentPrice,
            AuctionStatus status,
            java.time.LocalDateTime endTime,
            Auction auction
    ) {}
}
