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
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.VBox;
import uet.cs2043_9.group17.client.net.ApiClient;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.util.Dto;
import javafx.stage.Stage;
import javafx.scene.layout.FlowPane;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ResourceBundle;

/**
 * Lớp điều khiển giao diện màn hình chính của hệ thống đấu giá.
 * <p>
 * Quản lý hiển thị danh sách phiên đấu giá, chức năng tìm kiếm, lọc theo trạng thái,
 * và điều hướng đến các màn hình chi tiết hoặc đăng xuất.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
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
    @FXML private TableView<AuctionRow> tableAuctions;
    @FXML private TableColumn<AuctionRow, String> colId;
    @FXML private TableColumn<AuctionRow, String> colImage;
    @FXML private TableColumn<AuctionRow, String> colItem;
    @FXML private TableColumn<AuctionRow, String> colStartPrice;
    @FXML private TableColumn<AuctionRow, String> colCurrentPrice;
    @FXML private TableColumn<AuctionRow, String> colStatus;
    @FXML private TableColumn<AuctionRow, String> colEndTime;
    @FXML private TableColumn<AuctionRow, String> colAction;

    private AnchorPane scenePane;
    private User currentUser;
    private final ObservableList<AuctionRow> allRows = FXCollections.observableArrayList();
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Khởi tạo giao diện màn hình chính.
     * <p>
     * Thiết lập bảng dữ liệu, bộ lọc trạng thái và tải danh sách phiên đấu giá.
     * </p>
     *
     * @param url đường dẫn tài nguyên
     * @param rb  gói tài nguyên ngôn ngữ
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        //setupTable();
        setupStatusFilter();
        loadAuctions();
    }

    /**     * Tải danh sách phiên đấu giá vào FlowPane dạng card.     */
    private void loadAuctions() {
        allRows.clear();
        gridAuctions.getChildren().clear();  // ← Xóa card cũ

        try {
            java.util.List<Dto.AuctionSummaryDto> list = ApiClient.getInstance().listAuctions();
            for (Dto.AuctionSummaryDto a : list) {
                AuctionRow row = new AuctionRow(
                        a.auctionId(),
                        a.itemName() != null ? a.itemName() : "(?)",
                        a.imageUrl(),
                        a.currentPrice(),
                        a.currentPrice(),
                        a.status() != null ? a.status() : AuctionStatus.OPEN,
                        a.endTime() != null ? a.endTime() : LocalDateTime.now()
                );
                allRows.add(row);
                addCardToGrid(row);  // ← Thêm card vào FlowPane
            }
            lblStatus.setText("Đã tải " + allRows.size() + " phiên đấu giá từ server");
        } catch (ApiClient.ApiException e) {
            String msg = "NETWORK".equals(e.code())
                    ? "Không kết nối được server (http://localhost:7070). Hãy chạy ./run-server.sh trước."
                    : "Lỗi tải danh sách phiên: " + e.getMessage();
            lblStatus.setText(msg);
        }
    }

    /**     * Thêm 1 card vào FlowPane.     */
    private void addCardToGrid(AuctionRow row) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/card.fxml"));
            VBox card = loader.load();

            // ✅ Gán dữ liệu vào card
            CardController cardCtrl = loader.getController();
            if (cardCtrl != null) {
                cardCtrl.setData(row, this);  // `this` để callback handleViewAuction
            }

            gridAuctions.getChildren().add(card);
        } catch (IOException e) {
            System.err.println("Lỗi load card.fxml: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**     * Xử lý tìm kiếm (giữ nguyên logic, nhưng cập nhật FlowPane).     */
    @FXML
    private void handleSearch() {
        String keyword = txtSearch.getText().trim().toLowerCase();
        String filter = cmbStatus.getValue();

        gridAuctions.getChildren().clear();

        for (AuctionRow row : allRows) {
            boolean matchName = keyword.isEmpty() || row.itemName().toLowerCase().contains(keyword);
            boolean matchStatus = filter.equals("Tất cả") || row.status().name().equals(filter);

            if (matchName && matchStatus) {
                addCardToGrid(row);
            }
        }

        lblStatus.setText("Tìm thấy " + gridAuctions.getChildren().size() + " kết quả");
    }

    /**     * Reset lọc (giữ nguyên logic).     */
    @FXML
    private void handleReset() {
        txtSearch.clear();
        cmbStatus.setValue("Tất cả");
        loadAuctions();
    }

    // ...existing methods: handleCreate(), handleMyItems(), handleLogout(), etc... giữ nguyên

    /**     * Xử lý khi nhấn "Xem chi tiết" trên card.     */
    public void handleViewAuction(AuctionRow row) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/auction-detail.fxml"));
            Parent root = loader.load();

            AuctionDetailController detailCtrl = loader.getController();
            detailCtrl.setCurrentUser(currentUser);
            detailCtrl.setAuctionId(row.auctionId());

            Stage stage = (Stage) gridAuctions.getScene().getWindow();
            stage.setTitle("Auction System - Chi tiết phiên " + row.auctionId());
            stage.setResizable(true);

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblStatus.setText("Không mở được màn hình chi tiết: " + e.getMessage());
        }
    }

    /**
     * Thiết lập người dùng hiện tại sau khi đăng nhập thành công.
     * <p>
     * Được gọi từ {@link LoginController} để truyền thông tin người dùng.
     * Hiển thị lời chào và ẩn/hiện nút tạo phiên đấu giá dựa trên vai trò.
     * </p>
     *
     * @param user đối tượng {@link User} đã đăng nhập
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        updateUIForRole();
    }

    private void updateUIForRole() {
        String role = currentUser.getRole();
        lblWelcome.setText("Xin chào, " + currentUser.getUsername() + "  [" + role + "]");

        boolean isSeller = role.equals("SELLER");
        boolean isAdmin = role.equals("ADMIN");

        btnCreate.setVisible(isSeller || isAdmin);
        btnMyItems.setVisible(isSeller);
        btnAdminDashboard.setVisible(isAdmin);
    }

    /**
     * Thiết lập các cột và hành vi hiển thị cho bảng danh sách phiên đấu giá.
     * <p>
     * Định dạng giá tiền theo VNĐ, hiển thị trạng thái bằng tiếng Việt,
     * và thêm nút "Xem" ở cột hành động cho mỗi hàng.
     * </p>
     */
    private void setupTable() {
        colId          .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().auctionId()));
        colItem        .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().itemName()));
        colStartPrice  .setCellValueFactory(d -> new SimpleStringProperty(
                String.format("%,.0f VNĐ", d.getValue().startPrice())));
        colCurrentPrice.setCellValueFactory(d -> new SimpleStringProperty(
                String.format("%,.0f VNĐ", d.getValue().currentPrice())));
        colStatus      .setCellValueFactory(d -> new SimpleStringProperty(
                statusLabel(d.getValue().status())));
        colEndTime     .setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().endTime().format(FMT)));

        // Cột ảnh sản phẩm: nạp Image từ URL/file:// trong row.imageUrl()
        // Row cao 220px → màn hình ~3 row, tận dụng không gian để xem ảnh rõ
        tableAuctions.setFixedCellSize(220);
        tableAuctions.setStyle("-fx-font-size: 14px;");
        colImage.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().imageUrl()));
        colImage.setCellFactory(col -> new TableCell<>() {
            private final ImageView iv = new ImageView();
            {
                iv.setFitWidth(260);
                iv.setFitHeight(180);
                iv.setPreserveRatio(true);
                iv.setSmooth(true);
            }
            @Override
            protected void updateItem(String url, boolean empty) {
                super.updateItem(url, empty);
                if (empty || url == null || url.isBlank()) {
                    setGraphic(null);
                    return;
                }
                try {
                    iv.setImage(new Image(url, 520, 360, true, true, true));
                    setGraphic(iv);
                } catch (Exception ex) {
                    setGraphic(null);
                }
            }
        });

        // Cột hành động: nút "Xem chi tiết"
        colAction.setCellFactory(col -> new TableCell<>() {
            private final Button btn = new Button("Xem");
            {
                btn.setStyle("-fx-background-color: #2d6be4; -fx-text-fill: white;" +
                        "-fx-cursor: hand; -fx-font-size: 11px; -fx-background-radius: 3;");
                btn.setOnAction(e -> {
                    AuctionRow row = getTableView().getItems().get(getIndex());
                    handleViewAuction(row);
                });
            }
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
            }
        });

        tableAuctions.setItems(allRows);
    }

    /**
     * Thiết lập danh sách lựa chọn cho bộ lọc trạng thái phiên đấu giá.
     */
    private void setupStatusFilter() {
        cmbStatus.setItems(FXCollections.observableArrayList(
                "Tất cả", "OPEN", "RUNNING", "FINISHED", "CANCELED", "PAID"
        ));
        cmbStatus.setValue("Tất cả");
    }

    /**
     * Tải danh sách phiên đấu giá vào bảng hiển thị.
     * <p>
     * Hiện tại sử dụng dữ liệu mẫu để kiểm thử giao diện;
     * sẽ được thay thế bằng truy vấn cơ sở dữ liệu trong tương lai.
     * </p>
     */
    /*private void loadAuctions() {
        allRows.clear();
        try {
            java.util.List<Dto.AuctionSummaryDto> list = ApiClient.getInstance().listAuctions();
            for (Dto.AuctionSummaryDto a : list) {
                allRows.add(new AuctionRow(
                        a.auctionId(),
                        a.itemName() != null ? a.itemName() : "(?)",
                        a.imageUrl(),
                        a.currentPrice(),    // Server không trả startPrice ở summary; dùng currentPrice ở cột "Giá khởi điểm" nếu chưa có bid
                        a.currentPrice(),
                        a.status() != null ? a.status() : AuctionStatus.OPEN,
                        a.endTime() != null ? a.endTime() : LocalDateTime.now()
                ));
            }
            lblStatus.setText("Đã tải " + allRows.size() + " phiên đấu giá từ server");
        } catch (ApiClient.ApiException e) {
            String msg = "NETWORK".equals(e.code())
                    ? "Không kết nối được server (http://localhost:7070). Hãy chạy ./run-server.sh trước."
                    : "Lỗi tải danh sách phiên: " + e.getMessage();
            lblStatus.setText(msg);
        }
    }*/

    /**
     * Xử lý tìm kiếm phiên đấu giá theo từ khóa và trạng thái.
     */
    /*@FXML
    private void handleSearch() {
        String keyword = txtSearch.getText().trim().toLowerCase();
        String filter  = cmbStatus.getValue();

        ObservableList<AuctionRow> result = allRows.filtered(row -> {
            boolean matchName   = keyword.isEmpty() || row.itemName().toLowerCase().contains(keyword);
            boolean matchStatus = filter.equals("Tất cả") || row.status().name().equals(filter);
            return matchName && matchStatus;
        });

        tableAuctions.setItems(result);
        lblStatus.setText("Tìm thấy " + result.size() + " kết quả");
    }*/

    /**
     * Đặt lại bộ lọc tìm kiếm VÀ fetch lại danh sách từ server (REST GET /auctions),
     * để user thấy phiên đấu giá mới do Seller khác vừa tạo.
     */
    //@FXML
    /*private void handleReset() {
        txtSearch.clear();
        cmbStatus.setValue("Tất cả");
        loadAuctions();                       // fetch lại từ server, không chỉ reset filter local
        tableAuctions.setItems(allRows);
    }
    */
    /**
     * Mở form tạo phiên đấu giá mới (dành cho Seller).
     * <p>
     * Tải {@code auction-form.fxml}, truyền {@link User} hiện tại sang
     * {@link AuctionFormController}, đăng ký callback để cập nhật bảng
     * sau khi tạo xong, rồi chuyển scene của cửa sổ hiện tại.
     * </p>
     */
    @FXML
    private void handleCreate() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/auction-form.fxml"));
            Parent root = loader.load();

            AuctionFormController formCtrl = loader.getController();
            formCtrl.setCurrentUser(currentUser);
            formCtrl.setOnSave(a -> lblStatus.setText("Đã tạo phiên đấu giá: " + a.getAuctionId()));

            Stage stage = (Stage) tableAuctions.getScene().getWindow();
            stage.setTitle("Auction System - Tạo phiên đấu giá");
            stage.setResizable(true);

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblStatus.setText("Không mở được form tạo phiên: " + e.getMessage());
        }
    }

    /**
     * Mở màn hình quản lý vật phẩm của Seller (Thêm/Sửa/Xoá).
     * <p>
     * Tải {@code seller-items.fxml}, truyền {@link User} hiện tại sang
     * {@link SellerItemsController}, sau đó chuyển scene của cửa sổ hiện tại.
     * </p>
     */
    @FXML
    private void handleMyItems() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/seller-items.fxml"));
            Parent root = loader.load();

            SellerItemsController ctrl = loader.getController();
            ctrl.setCurrentUser(currentUser);

            Stage stage = (Stage) tableAuctions.getScene().getWindow();
            stage.setTitle("Auction System - Vật phẩm của tôi");
            stage.setResizable(true);

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblStatus.setText("Không mở được màn hình vật phẩm: " + e.getMessage());
        }
    }

    /**
     * Xử lý sự kiện khi người dùng nhấn nút "Xem" trên một hàng đấu giá.
     * <p>
     * Tải màn hình chi tiết ({@code auction-detail.fxml}), truyền mã phiên
     * và người dùng hiện tại sang {@link AuctionDetailController}, sau đó
     * chuyển scene của cửa sổ hiện tại.
     * </p>
     *
     * @param row hàng dữ liệu {@link AuctionRow} của phiên đấu giá được chọn
     */
    /*private void handleViewAuction(AuctionRow row) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/auction-detail.fxml"));
            Parent root = loader.load();

            AuctionDetailController detailCtrl = loader.getController();
            detailCtrl.setCurrentUser(currentUser);
            // Detail controller sẽ tự load qua ApiClient + subscribe SocketSubscriber
            detailCtrl.setAuctionId(row.auctionId());

            Stage stage = (Stage) tableAuctions.getScene().getWindow();
            stage.setTitle("Auction System - Chi tiết phiên " + row.auctionId());
            stage.setResizable(true);       // detail là màn hình chính: cho phép resize/maximize/full-screen

            if (stage.isFullScreen() || stage.isMaximized()) {
                // Đang full-screen/maximized: chỉ đổi root để giữ nguyên trạng thái cửa sổ (tránh giật trên macOS)
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();        // co/giãn cửa sổ khớp với prefSize của FXML mới
                stage.centerOnScreen();     // căn giữa cửa sổ trên màn hình
            }
        } catch (IOException e) {
            lblStatus.setText("Không mở được màn hình chi tiết: " + e.getMessage());
        }
    }
    */
    /**
     * Mở trang quản trị viên (chỉ hiện cho tài khoản có role ADMIN).
     * <p>
     * Tải {@code admin-dashboard.fxml}, truyền {@link User} hiện tại sang
     * {@link AdminController}, sau đó chuyển scene của cửa sổ hiện tại.
     * </p>
     */
    @FXML
    private void handleOpenAdmin() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/admin-dashboard.fxml"));
            Parent root = loader.load();

            AdminController adminCtrl = loader.getController();
            adminCtrl.setCurrentUser(currentUser);

            Stage stage = (Stage) tableAuctions.getScene().getWindow();
            stage.setTitle("Auction System - Trang quản trị");
            stage.setResizable(true);

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblStatus.setText("Không mở được trang quản trị: " + e.getMessage());
        }
    }

    /**
     * Xử lý đăng xuất và quay về màn hình đăng nhập.
     *
     * @throws IOException nếu không thể tải file FXML đăng nhập
     */
    @FXML
    private void handleLogout() throws IOException {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Xác nhận đăng xuất");
        alert.setHeaderText("Bạn có chắc muốn đăng xuất?");
        if (alert.showAndWait().get() == ButtonType.OK) {
            ApiClient.getInstance().logout();  // gọi API logout để server hủy session
        } else {
            return; // hủy đăng xuất nếu người dùng chọn Cancel
        }

        Parent root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
        Stage stage  = (Stage) tableAuctions.getScene().getWindow();

        // Login là dialog cố định: thoát full-screen/maximized trước khi snap về prefSize
        if (stage.isFullScreen())  stage.setFullScreen(false);
        if (stage.isMaximized())   stage.setMaximized(false);

        stage.setScene(new Scene(root));
        stage.setTitle("Auction System - Đăng nhập");
        stage.setResizable(false);      // login là dialog: không cho resize
        stage.sizeToScene();            // co/giãn cửa sổ khớp với prefSize của FXML mới
        stage.centerOnScreen();         // căn giữa cửa sổ trên màn hình
    }

    /**
     * Chuyển trạng thái phiên đấu giá sang nhãn tiếng Việt để hiển thị.
     *
     * @param s trạng thái cần chuyển đổi
     * @return chuỗi nhãn tiếng Việt tương ứng với trạng thái
     */
    private String statusLabel(AuctionStatus s) {
        return switch (s) {
            case OPEN     -> "Sắp diễn ra";
            case RUNNING  -> "Đang chạy";
            case FINISHED -> "Đã kết thúc";
            case PAID     -> "Đã thanh toán";
            case CANCELED -> "Đã hủy";
        };
    }

    /**
     * Bản ghi (record) đại diện cho một hàng trong bảng danh sách đấu giá.
     *
     * @param auctionId    mã phiên đấu giá
     * @param itemName     tên sản phẩm
     * @param imageUrl     URL ảnh sản phẩm (có thể null/blank nếu seller chưa upload)
     * @param startPrice   giá khởi điểm
     * @param currentPrice giá hiện tại
     * @param status       trạng thái phiên đấu giá
     * @param endTime      thời gian kết thúc
     */
    public record AuctionRow(
            String auctionId,
            String itemName,
            String imageUrl,
            double startPrice,
            double currentPrice,
            AuctionStatus status,
            LocalDateTime endTime
    ) {}
}