package uet.cs2043_9.group17.controller;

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
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;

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
 * Đình chỉ tài khoản hiện tại được lưu trong tập {@link #SUSPENDED_USER_IDS}
 * (in-memory). Khi DB có cột {@code status} cho bảng {@code users}, chuyển
 * sang lưu trong DB.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class AdminController implements Initializable {

    @FXML private Label lblWelcome;
    @FXML private Label lblStatus;

    // ===== Tab Users =====
    @FXML private TextField txtSearchUser;
    @FXML private TableView<UserRow> tableUsers;
    @FXML private TableColumn<UserRow, String> colUserId;
    @FXML private TableColumn<UserRow, String> colUserName;
    @FXML private TableColumn<UserRow, String> colUserEmail;
    @FXML private TableColumn<UserRow, String> colUserRole;
    @FXML private TableColumn<UserRow, String> colUserStatus;
    @FXML private TableColumn<UserRow, String> colUserAction;

    // ===== Tab Auctions =====
    @FXML private TableView<AuctionRow> tableAuctions;
    @FXML private TableColumn<AuctionRow, String> colAucId;
    @FXML private TableColumn<AuctionRow, String> colAucItem;
    @FXML private TableColumn<AuctionRow, String> colAucSeller;
    @FXML private TableColumn<AuctionRow, String> colAucPrice;
    @FXML private TableColumn<AuctionRow, String> colAucStatus;
    @FXML private TableColumn<AuctionRow, String> colAucEndTime;
    @FXML private TableColumn<AuctionRow, String> colAucAction;

    private User currentUser;
    private Admin adminProxy;        // chỉ dùng nếu currentUser là Admin
    private final ObservableList<UserRow> userRows = FXCollections.observableArrayList();
    private final ObservableList<AuctionRow> auctionRows = FXCollections.observableArrayList();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Tập UID của các tài khoản đang bị đình chỉ. Lưu in-memory tới khi DB có cột status.
     * Toàn cục (static) để giữ trạng thái qua các lần mở/đóng dashboard trong cùng session.
     */
    private static final Set<String> SUSPENDED_USER_IDS = new HashSet<>();

    /**
     * Cho phép kiểm tra một user có đang bị đình chỉ hay không, dùng từ nơi khác
     * (ví dụ {@link LoginController} có thể chặn đăng nhập nếu đã suspended).
     *
     * @param uid mã định danh user
     * @return {@code true} nếu user đang bị đình chỉ
     */
    public static boolean isSuspended(String uid) {
        return SUSPENDED_USER_IDS.contains(uid);
    }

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
                        SUSPENDED_USER_IDS.contains(d.id())
                ));
            }
            lblStatus.setText("Đã tải " + userRows.size() + " tài khoản");
        } catch (ApiClient.ApiException e) {
            lblStatus.setText("Không tải được danh sách user: " + e.getMessage());
        }
    }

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

    @FXML
    private void handleRefreshUsers() {
        txtSearchUser.clear();
        loadUsers();
    }

    private void handleToggleSuspend(UserRow row) {
        boolean willSuspend = !row.suspended();
        String action = willSuspend ? "đình chỉ" : "gỡ đình chỉ cho";

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận");
        confirm.setHeaderText("Bạn có chắc muốn " + action + " tài khoản này?");
        confirm.setContentText(row.username() + " (" + row.email() + ")");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK) return;

        if (willSuspend) {
            SUSPENDED_USER_IDS.add(row.id());
            // Vẫn gọi method nghiệp vụ trên Admin entity để giữ contract OOP
            if (adminProxy != null) {
                adminProxy.suspend(rebuildUserStub(row));
            }
        } else {
            SUSPENDED_USER_IDS.remove(row.id());
        }
        lblStatus.setText("Đã " + action + " " + row.username());
        loadUsers();
    }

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
     */
    private User rebuildUserStub(UserRow row) {
        return new uet.cs2043_9.group17.model.entity.Bidder(
                row.id(), null, row.username(), row.email(), "", row.role());
    }

    // ============================================================
    //   AUCTION TAB
    // ============================================================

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

    @FXML
    private void handleRefreshAuctions() {
        loadAuctions();
        lblStatus.setText("Đã làm mới danh sách phiên đấu giá");
    }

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

    private String shortId(String id) {
        return id == null ? "" : (id.length() > 8 ? id.substring(0, 8) : id);
    }

    // ============================================================
    //   ROW RECORDS
    // ============================================================

    /**
     * Bản ghi một dòng trong bảng quản lý người dùng.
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
