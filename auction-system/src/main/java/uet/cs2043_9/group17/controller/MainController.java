package uet.cs2043_9.group17.controller;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import uet.cs2043_9.group17.client.net.ApiClient;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * Controller cho màn hình chính: hiển thị danh sách phiên đấu giá dạng card,
 * hỗ trợ tìm kiếm/lọc và điều hướng sang các màn hình nghiệp vụ.
 */
public class MainController implements Initializable {

    @FXML private Label lblWelcome;
    @FXML private Label lblStatus;
    @FXML private TextField txtSearch;
    @FXML private ComboBox<String> cmbStatus;
    @FXML private Button btnCreate;
    @FXML private Button btnMyItems;
    @FXML private Button btnAdminDashboard;
    @FXML private FlowPane gridAuctions;

    private User currentUser;
    private final ObservableList<AuctionRow> allRows = FXCollections.observableArrayList();

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        setupStatusFilter();
        loadAuctions();
    }

    private void setupStatusFilter() {
        cmbStatus.setItems(FXCollections.observableArrayList(
                "Tất cả",
                statusLabel(AuctionStatus.OPEN),
                statusLabel(AuctionStatus.RUNNING),
                statusLabel(AuctionStatus.FINISHED),
                statusLabel(AuctionStatus.CANCELED),
                statusLabel(AuctionStatus.PAID)
        ));
        cmbStatus.setValue("Tất cả");
    }

    private void loadAuctions() {
        allRows.clear();
        gridAuctions.getChildren().clear();

        try {
            List<Dto.AuctionSummaryDto> list = ApiClient.getInstance().listAuctions();
            for (Dto.AuctionSummaryDto dto : list) {
                allRows.add(AuctionRow.fromDto(dto));
            }
            renderAuctionRows(allRows);
            lblStatus.setText(allRows.isEmpty()
                    ? "Chưa có phiên đấu giá nào."
                    : "Đã tải " + allRows.size() + " phiên đấu giá từ server");
        } catch (ApiClient.ApiException e) {
            String msg = "NETWORK".equals(e.code())
                    ? "Không kết nối được server (http://localhost:7070). Hãy chạy ./run-server.sh trước."
                    : "Lỗi tải danh sách phiên: " + e.getMessage();
            lblStatus.setText(msg);
        }
    }

    private void renderAuctionRows(List<AuctionRow> rows) {
        gridAuctions.getChildren().clear();
        for (AuctionRow row : rows) {
            addCardToGrid(row);
        }
    }

    private void addCardToGrid(AuctionRow row) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/card.fxml"));
            VBox card = loader.load();
            CardController cardCtrl = loader.getController();
            cardCtrl.setData(row, this);
            gridAuctions.getChildren().add(card);
        } catch (IOException e) {
            lblStatus.setText("Không thể hiển thị card phiên " + row.auctionId() + ": " + e.getMessage());
        }
    }

    @FXML
    private void handleSearch() {
        String keyword = txtSearch.getText() == null
                ? ""
                : txtSearch.getText().trim().toLowerCase(Locale.ROOT);
        String filter = cmbStatus.getValue() == null ? "Tất cả" : cmbStatus.getValue();

        List<AuctionRow> result = allRows.stream()
                .filter(row -> matchesKeyword(row, keyword))
                .filter(row -> matchesStatus(row, filter))
                .toList();

        renderAuctionRows(result);
        lblStatus.setText("Tìm thấy " + result.size() + " kết quả");
    }

    @FXML
    private void handleReset() {
        txtSearch.clear();
        cmbStatus.setValue("Tất cả");
        loadAuctions();
    }

    public void handleViewAuction(AuctionRow row) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/auction-detail.fxml"));
            Parent root = loader.load();

            AuctionDetailController detailCtrl = loader.getController();
            detailCtrl.setCurrentUser(currentUser);
            detailCtrl.setAuctionId(row.auctionId());

            showRoot(root, "Auction System - Chi tiết phiên " + row.auctionId(), true);
        } catch (IOException e) {
            lblStatus.setText("Không mở được màn hình chi tiết: " + e.getMessage());
        }
    }

    public void setCurrentUser(User user) {
        this.currentUser = user;
        updateUIForRole();
    }

    private void updateUIForRole() {
        if (currentUser == null) {
            lblWelcome.setText("Xin chào, ...");
            setButtonVisible(btnCreate, false);
            setButtonVisible(btnMyItems, false);
            setButtonVisible(btnAdminDashboard, false);
            return;
        }

        String role = currentUser.getRole();
        lblWelcome.setText("Xin chào, " + currentUser.getUsername() + "  [" + role + "]");

        boolean isSeller = "SELLER".equals(role);
        boolean isAdmin = "ADMIN".equals(role);

        setButtonVisible(btnCreate, isSeller || isAdmin);
        setButtonVisible(btnMyItems, isSeller);
        setButtonVisible(btnAdminDashboard, isAdmin);
    }

    private void setButtonVisible(Button button, boolean visible) {
        button.setVisible(visible);
        button.setManaged(visible);
    }

    @FXML
    private void handleCreate() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/auction-form.fxml"));
            Parent root = loader.load();

            AuctionFormController formCtrl = loader.getController();
            formCtrl.setCurrentUser(currentUser);
            formCtrl.setOnSave(a -> lblStatus.setText("Đã tạo phiên đấu giá: " + a.getAuctionId()));

            showRoot(root, "Auction System - Tạo phiên đấu giá", true);
        } catch (IOException e) {
            lblStatus.setText("Không mở được form tạo phiên: " + e.getMessage());
        }
    }

    @FXML
    private void handleMyItems() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/seller-items.fxml"));
            Parent root = loader.load();

            SellerItemsController ctrl = loader.getController();
            ctrl.setCurrentUser(currentUser);

            showRoot(root, "Auction System - Vật phẩm của tôi", true);
        } catch (IOException e) {
            lblStatus.setText("Không mở được màn hình vật phẩm: " + e.getMessage());
        }
    }

    @FXML
    private void handleOpenAdmin() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/admin-dashboard.fxml"));
            Parent root = loader.load();

            AdminController adminCtrl = loader.getController();
            adminCtrl.setCurrentUser(currentUser);

            showRoot(root, "Auction System - Trang quản trị", true);
        } catch (IOException e) {
            lblStatus.setText("Không mở được trang quản trị: " + e.getMessage());
        }
    }

    @FXML
    private void handleLogout() throws IOException {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Xác nhận đăng xuất");
        alert.setHeaderText("Bạn có chắc muốn đăng xuất?");
        if (alert.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        ApiClient.getInstance().logout();

        Parent root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
        Stage stage = currentStage();

        if (stage.isFullScreen()) stage.setFullScreen(false);
        if (stage.isMaximized()) stage.setMaximized(false);

        stage.setScene(new Scene(root));
        stage.setTitle("Auction System - Đăng nhập");
        stage.setResizable(false);
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    private void showRoot(Parent root, String title, boolean resizable) {
        Stage stage = currentStage();
        stage.setTitle(title);
        stage.setResizable(resizable);

        if (stage.isFullScreen() || stage.isMaximized()) {
            stage.getScene().setRoot(root);
        } else {
            stage.setScene(new Scene(root));
            stage.sizeToScene();
            stage.centerOnScreen();
        }
    }

    private Stage currentStage() {
        return (Stage) gridAuctions.getScene().getWindow();
    }

    private boolean matchesKeyword(AuctionRow row, String keyword) {
        if (keyword.isEmpty()) return true;
        return row.itemName().toLowerCase(Locale.ROOT).contains(keyword)
                || row.category().toLowerCase(Locale.ROOT).contains(keyword)
                || row.auctionId().toLowerCase(Locale.ROOT).contains(keyword);
    }

    private boolean matchesStatus(AuctionRow row, String filter) {
        return "Tất cả".equals(filter) || statusLabel(row.status()).equals(filter);
    }

    public static String statusLabel(AuctionStatus s) {
        return switch (s) {
            case OPEN -> "Sắp diễn ra";
            case RUNNING -> "Đang chạy";
            case FINISHED -> "Đã kết thúc";
            case PAID -> "Đã thanh toán";
            case CANCELED -> "Đã hủy";
        };
    }

    public record AuctionRow(
            String auctionId,
            String itemName,
            String category,
            String imageUrl,
            double currentPrice,
            AuctionStatus status,
            LocalDateTime startTime,
            LocalDateTime endTime,
            String currentLeaderUsername,
            int bidCount
    ) {
        static AuctionRow fromDto(Dto.AuctionSummaryDto dto) {
            AuctionStatus status = dto.status() != null ? dto.status() : AuctionStatus.OPEN;
            return new AuctionRow(
                    textOr(dto.auctionId(), "(?)"),
                    textOr(dto.itemName(), "(?)"),
                    textOr(dto.category(), "Chưa phân loại"),
                    dto.imageUrl(),
                    dto.currentPrice(),
                    status,
                    dto.startTime(),
                    dto.endTime(),
                    textOr(dto.currentLeaderUsername(), ""),
                    dto.bidCount()
            );
        }

        private static String textOr(String value, String fallback) {
            return value == null || value.isBlank() ? fallback : value;
        }
    }
}
