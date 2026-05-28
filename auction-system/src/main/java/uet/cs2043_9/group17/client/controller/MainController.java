package uet.cs2043_9.group17.client.controller;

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
 * Lớp điều khiển giao diện màn hình chính của hệ thống đấu giá.
 * <p>
 * Hiển thị danh sách phiên đấu giá dưới dạng các thẻ (card) trong một
 * {@link FlowPane}; hỗ trợ tìm kiếm theo tên/danh mục/mã phiên, lọc theo
 * trạng thái và điều hướng sang các màn hình nghiệp vụ (tạo phiên, vật phẩm
 * của tôi, chi tiết phiên, trang quản trị, đăng xuất).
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

    private User currentUser;
    private final ObservableList<AuctionRow> allRows = FXCollections.observableArrayList();

    /**
     * Khởi tạo giao diện màn hình chính.
     * <p>
     * Thiết lập bộ lọc trạng thái và tải danh sách phiên đấu giá từ server.
     * </p>
     *
     * @param url đường dẫn tài nguyên
     * @param rb  gói tài nguyên ngôn ngữ
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        setupStatusFilter();
        loadAuctions();
    }

    /**
     * Thiết lập danh sách lựa chọn cho bộ lọc trạng thái phiên đấu giá.
     * <p>
     * Các nhãn hiển thị được lấy qua {@link #statusLabel(AuctionStatus)} để
     * đồng bộ với pill trạng thái trên card và với điều kiện lọc.
     * </p>
     */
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

    /**
     * Tải danh sách phiên đấu giá từ server và hiển thị ra lưới card.
     * <p>
     * Gọi {@link ApiClient#listAuctions()}, chuyển từng {@code DTO} sang
     * {@link AuctionRow} rồi dựng card cho từng phiên. Nếu lỗi mạng/lỗi server,
     * hiển thị thông báo gợi ý ở {@code lblStatus}.
     * </p>
     */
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

    /**
     * Dựng lại toàn bộ lưới card từ danh sách hàng đã cho.
     *
     * @param rows danh sách phiên đấu giá cần hiển thị
     */
    private void renderAuctionRows(List<AuctionRow> rows) {
        gridAuctions.getChildren().clear();
        for (AuctionRow row : rows) {
            addCardToGrid(row);
        }
    }

    /**
     * Tải template {@code card.fxml}, đổ dữ liệu của một phiên đấu giá vào
     * {@link CardController}, rồi thêm card vào {@link #gridAuctions}.
     *
     * @param row dữ liệu phiên đấu giá cần hiển thị
     */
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

    /**
     * Xử lý tìm kiếm phiên đấu giá theo từ khóa và bộ lọc trạng thái.
     * <p>
     * Từ khóa được so khớp (không phân biệt hoa/thường) với tên vật phẩm,
     * danh mục và mã phiên. Kết quả được render lại vào lưới card.
     * </p>
     */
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

    /**
     * Đặt lại bộ lọc tìm kiếm và tải lại danh sách phiên từ server.
     * <p>
     * Nhờ gọi {@link #loadAuctions()}, người dùng cũng sẽ thấy được các phiên
     * mới do Seller khác vừa tạo, chứ không chỉ reset bộ lọc cục bộ.
     * </p>
     */
    @FXML
    private void handleReset() {
        txtSearch.clear();
        cmbStatus.setValue("Tất cả");
        loadAuctions();
    }

    /**
     * Mở màn hình chi tiết của một phiên đấu giá khi người dùng nhấn
     * "Xem chi tiết" trên card.
     * <p>
     * Tải {@code auction-detail.fxml}, truyền {@link User} hiện tại và mã phiên
     * sang {@link AuctionDetailController}, sau đó chuyển scene của cửa sổ
     * hiện tại qua {@link #showRoot(Parent, String, boolean)}.
     * </p>
     *
     * @param row hàng dữ liệu của phiên đấu giá được chọn
     */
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

    /**
     * Thiết lập người dùng hiện tại sau khi đăng nhập thành công.
     * <p>
     * Được gọi từ {@link LoginController} để truyền thông tin tài khoản.
     * Sau khi gán, cập nhật lời chào và ẩn/hiện các nút theo vai trò.
     * </p>
     *
     * @param user đối tượng {@link User} đã đăng nhập
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        updateUIForRole();
    }

    /**
     * Cập nhật các nút trên thanh header dựa theo vai trò của người dùng:
     * BIDDER chỉ xem; SELLER thêm "Tạo phiên" và "Vật phẩm của tôi";
     * ADMIN thêm "Tạo phiên" và "Trang quản trị".
     */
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

    /**
     * Ẩn/hiện một nút đồng thời gỡ nó khỏi layout khi ẩn.
     * <p>
     * Gọi cả {@code setVisible} lẫn {@code setManaged} để khi nút bị ẩn, nó
     * không còn chiếm khoảng trắng trong {@code HBox} header.
     * </p>
     *
     * @param button  nút cần điều chỉnh
     * @param visible {@code true} để hiển thị, {@code false} để ẩn
     */
    private void setButtonVisible(Button button, boolean visible) {
        button.setVisible(visible);
        button.setManaged(visible);
    }

    /**
     * Mở form tạo phiên đấu giá mới (dành cho Seller và Admin).
     * <p>
     * Tải {@code auction-form.fxml}, truyền {@link User} hiện tại sang
     * {@link AuctionFormController}, đăng ký callback để cập nhật thanh trạng
     * thái sau khi tạo xong, rồi chuyển scene của cửa sổ hiện tại.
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

            showRoot(root, "Auction System - Tạo phiên đấu giá", true);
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

            showRoot(root, "Auction System - Vật phẩm của tôi", true);
        } catch (IOException e) {
            lblStatus.setText("Không mở được màn hình vật phẩm: " + e.getMessage());
        }
    }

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

            showRoot(root, "Auction System - Trang quản trị", true);
        } catch (IOException e) {
            lblStatus.setText("Không mở được trang quản trị: " + e.getMessage());
        }
    }

    /**
     * Xử lý đăng xuất và quay về màn hình đăng nhập.
     * <p>
     * Hiển thị hộp thoại xác nhận; nếu người dùng đồng ý, gọi API logout để
     * server hủy session rồi nạp lại {@code login.fxml} vào cửa sổ hiện tại.
     * </p>
     *
     * @throws IOException nếu không thể tải file FXML đăng nhập
     */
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

    /**
     * Chuyển cửa sổ hiện tại sang scene mới, giữ nguyên trạng thái fullscreen
     * hoặc maximized nếu đang bật (tránh giật/nháy trên macOS).
     *
     * @param root      root node của FXML đã load
     * @param title     tiêu đề mới cho cửa sổ
     * @param resizable {@code true} cho phép thay đổi kích thước cửa sổ
     */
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

    /**
     * @return {@link Stage} hiện tại của màn hình chính, lấy từ
     *         {@link #gridAuctions}.
     */
    private Stage currentStage() {
        return (Stage) gridAuctions.getScene().getWindow();
    }

    /**
     * Kiểm tra một hàng có khớp với từ khóa tìm kiếm hay không.
     * <p>
     * So khớp không phân biệt hoa/thường với tên vật phẩm, danh mục và mã phiên.
     * </p>
     *
     * @param row     hàng cần kiểm tra
     * @param keyword từ khóa đã được chuẩn hóa về chữ thường
     * @return {@code true} nếu khớp, hoặc nếu từ khóa rỗng
     */
    private boolean matchesKeyword(AuctionRow row, String keyword) {
        if (keyword.isEmpty()) return true;
        return row.itemName().toLowerCase(Locale.ROOT).contains(keyword)
                || row.category().toLowerCase(Locale.ROOT).contains(keyword)
                || row.auctionId().toLowerCase(Locale.ROOT).contains(keyword);
    }

    /**
     * Kiểm tra một hàng có khớp với bộ lọc trạng thái hay không.
     *
     * @param row    hàng cần kiểm tra
     * @param filter giá trị đang chọn trong {@code cmbStatus}
     * @return {@code true} nếu lọc "Tất cả" hoặc nhãn trạng thái trùng khớp
     */
    private boolean matchesStatus(AuctionRow row, String filter) {
        return "Tất cả".equals(filter) || statusLabel(row.status()).equals(filter);
    }

    /**
     * Chuyển {@link AuctionStatus} sang nhãn tiếng Việt để hiển thị.
     * <p>
     * Dùng chung cho card, ComboBox lọc và logic so khớp để tránh lệch chữ
     * giữa các nơi.
     * </p>
     *
     * @param s trạng thái phiên đấu giá
     * @return nhãn tiếng Việt tương ứng
     */
    public static String statusLabel(AuctionStatus s) {
        return switch (s) {
            case OPEN -> "Sắp diễn ra";
            case RUNNING -> "Đang chạy";
            case FINISHED -> "Đã kết thúc";
            case PAID -> "Đã thanh toán";
            case CANCELED -> "Đã hủy";
        };
    }

    /**
     * Bản ghi (record) đại diện cho dữ liệu của một phiên đấu giá hiển thị
     * trên card. Tách khỏi {@link Dto.AuctionSummaryDto} để controller có thể
     * dùng các giá trị đã được chuẩn hóa (không null, có fallback).
     *
     * @param auctionId             mã phiên đấu giá
     * @param itemName              tên vật phẩm
     * @param category              danh mục vật phẩm
     * @param imageUrl              URL ảnh sản phẩm, có thể {@code null}
     * @param currentPrice          giá hiện tại
     * @param status                trạng thái phiên đấu giá
     * @param startTime             thời điểm bắt đầu, có thể {@code null}
     * @param endTime               thời điểm kết thúc, có thể {@code null}
     * @param currentLeaderUsername tên người đang dẫn đầu, rỗng nếu chưa có
     * @param bidCount              số lượt đặt giá
     */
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
        /**
         * Tạo {@link AuctionRow} từ DTO server trả về, áp fallback cho các
         * trường có thể null/blank để tránh hiển thị "null" trên UI.
         *
         * @param dto bản ghi tóm tắt phiên đấu giá từ server
         * @return {@link AuctionRow} đã được chuẩn hóa
         */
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

        /**
         * Trả về {@code value} nếu khác null và không rỗng, ngược lại trả về
         * giá trị mặc định {@code fallback}.
         *
         * @param value    chuỗi có thể {@code null} hoặc rỗng
         * @param fallback giá trị dùng khi {@code value} trống
         * @return chuỗi an toàn để hiển thị trên UI
         */
        private static String textOr(String value, String fallback) {
            return value == null || value.isBlank() ? fallback : value;
        }
    }
}
