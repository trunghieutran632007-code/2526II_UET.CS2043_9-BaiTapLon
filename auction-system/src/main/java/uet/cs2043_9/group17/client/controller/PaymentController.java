package uet.cs2043_9.group17.client.controller;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.payment.PaymentService;
import uet.cs2043_9.group17.payment.VnpayPaymentService;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.Optional;
import java.util.ResourceBundle;

/**
 * Lớp điều khiển màn hình thanh toán phiên đấu giá.
 * <p>
 * Quy trình thanh toán dự kiến:
 * </p>
 * <ol>
 *   <li>Người thắng phiên (winner) mở màn hình này từ AuctionDetailController.</li>
 *   <li>Bấm "Thanh toán qua VNPay" — controller build URL bằng
 *       {@link VnpayPaymentService#buildPaymentUrl} và mở trình duyệt mặc định.</li>
 *   <li>Sau khi giao dịch xong trên cổng VNPay, người dùng quay lại app và
 *       bấm "Tôi đã thanh toán xong" — controller xác nhận qua
 *       {@link PaymentService#processPayment} và đặt {@link Auction#setStatus(AuctionStatus)}
 *       thành {@link AuctionStatus#PAID}.</li>
 * </ol>
 * <p>
 * Có thêm nút "Mô phỏng đã thanh toán (demo)" để test luồng end-to-end
 * mà không cần tài khoản merchant VNPay thật.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class PaymentController implements Initializable {

    @FXML private Label lblAuctionId;
    @FXML private Label lblItemName;
    @FXML private Label lblSellerName;
    @FXML private Label lblWinnerName;
    @FXML private Label lblWinningPrice;
    @FXML private Label lblStatus;

    @FXML private Button btnPay;
    @FXML private Button btnSimulate;
    @FXML private Button btnConfirm;
    @FXML private Label lblWelcome;

    private User currentUser;
    private Auction auction;
    private double amountToPay;

    private final PaymentService paymentService = new VnpayPaymentService();

    /**
     * Khởi tạo controller sau khi FXML được nạp.
     * <p>
     * Không nạp dữ liệu ngay — toàn bộ thông tin phiên đấu giá chỉ có sau khi
     * {@link #setAuction(Auction)} được gọi từ màn hình điều hướng tới.
     * </p>
     *
     * @param url đường dẫn tài nguyên FXML
     * @param rb  gói tài nguyên ngôn ngữ
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        // Nội dung sẽ được điền sau khi setAuction() được gọi.
    }

    /**
     * Truyền người dùng hiện tại để xác minh chỉ winner mới được thanh toán.
     *
     * @param user người dùng đã đăng nhập
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        if (lblWelcome != null && user != null) {
            lblWelcome.setText("Xin chào, " + user.getUsername() + "  [" + user.getRole() + "]");
        }
    }

    /**
     * Truyền phiên đấu giá cần thanh toán và nạp dữ liệu vào UI.
     * <p>
     * Kiểm tra: phiên phải FINISHED, người dùng phải là winner. Nếu sai,
     * disable các nút thanh toán và hiển thị lý do ở {@link #lblStatus}.
     * </p>
     *
     * @param auction phiên đấu giá cần thanh toán
     */
    public void setAuction(Auction auction) {
        this.auction = auction;
        if (auction == null) {
            lblStatus.setText("Không tìm thấy phiên đấu giá.");
            disablePaymentButtons();
            return;
        }

        this.amountToPay = auction.getCurrentPrice();

        lblAuctionId.setText(shortId(auction.getAuctionId()));
        lblItemName .setText(auction.getItem() == null
                ? "(chưa gán vật phẩm)" : auction.getItem().getName());
        lblSellerName.setText(auction.getSeller() == null
                ? "—" : auction.getSeller().getUsername());
        lblWinnerName.setText(auction.getCurrentLeader() == null
                ? "—" : auction.getCurrentLeader().getUsername());
        lblWinningPrice.setText(String.format("%,.0f VNĐ", amountToPay));

        validateAccess();
    }

    /**
     * Kiểm tra điều kiện được phép thanh toán; cập nhật trạng thái và disable nút nếu sai.
     */
    private void validateAccess() {
        AuctionStatus status = auction.getStatus();
        if (status == AuctionStatus.PAID) {
            lblStatus.setText("Phiên này đã được thanh toán trước đó.");
            disablePaymentButtons();
            return;
        }
        if (status != AuctionStatus.FINISHED) {
            lblStatus.setText("Phiên chưa kết thúc — chỉ thanh toán được khi trạng thái FINISHED.");
            disablePaymentButtons();
            return;
        }
        if (currentUser != null && auction.getCurrentLeader() != null
                && !currentUser.getId().equals(auction.getCurrentLeader().getId())) {
            lblStatus.setText("Chỉ người thắng phiên (" + auction.getCurrentLeader().getUsername()
                    + ") mới được thanh toán.");
            disablePaymentButtons();
            return;
        }
        lblStatus.setText("Sẵn sàng thanh toán. Bấm 'Thanh toán qua VNPay' để bắt đầu.");
    }

    /**
     * Vô hiệu hoá toàn bộ nút thanh toán (cả VNPay thật và nút mô phỏng demo).
     * Gọi khi phiên không đủ điều kiện thanh toán (chưa FINISHED, đã PAID,
     * hoặc người xem không phải winner).
     */
    private void disablePaymentButtons() {
        btnPay.setDisable(true);
        btnSimulate.setDisable(true);
    }

    /**
     * Build URL VNPay sandbox và mở trình duyệt mặc định.
     * Sau khi mở, hiển thị nút "Tôi đã thanh toán xong" để user xác nhận sau khi giao dịch xong.
     */
    @FXML
    private void handlePayVnpay() {
        if (auction == null) return;

        String orderId   = auction.getAuctionId();
        String orderInfo = "Thanh toan dau gia " + shortId(orderId);
        String ipAddr    = "127.0.0.1";

        String url;
        try {
            VnpayPaymentService vnp = (VnpayPaymentService) paymentService;
            url = vnp.buildPaymentUrl(orderId, (long) amountToPay, orderInfo, ipAddr);
        } catch (Exception ex) {
            lblStatus.setText("Lỗi build URL VNPay: " + ex.getMessage());
            return;
        }

        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                lblStatus.setText("Hệ điều hành không hỗ trợ mở trình duyệt tự động. URL: " + url);
                return;
            }
        } catch (IOException | URISyntaxException ex) {
            lblStatus.setText("Không mở được trình duyệt: " + ex.getMessage());
            return;
        }

        lblStatus.setText("Đã mở cổng VNPay trên trình duyệt. Sau khi giao dịch xong, "
                + "bấm 'Tôi đã thanh toán xong' để xác nhận.");
        btnPay.setDisable(true);
        btnConfirm.setVisible(true);
        btnConfirm.setManaged(true);
    }

    /**
     * Xác nhận thanh toán đã hoàn tất (sau khi user quay lại từ trình duyệt VNPay).
     * <p>
     * Trong impl đầy đủ, controller sẽ query VNPay API để xác thực giao dịch
     * trước khi mark PAID. Hiện tại tin tưởng user, gọi
     * {@link PaymentService#processPayment} (log placeholder) rồi mark PAID.
     * </p>
     */
    @FXML
    private void handleConfirmPaid() {
        boolean ok = paymentService.processPayment(
                currentUser == null ? "?" : currentUser.getId(), amountToPay);
        if (!ok) {
            lblStatus.setText("VNPay không xác nhận giao dịch — thanh toán thất bại.");
            return;
        }
        markAuctionPaid("VNPay");
    }

    /**
     * Đường tắt cho demo: bỏ qua VNPay, mark PAID ngay.
     */
    @FXML
    private void handleSimulatePaid() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Mô phỏng thanh toán");
        confirm.setHeaderText("Bạn có chắc muốn mô phỏng giao dịch thành công?");
        confirm.setContentText("Hành động này chỉ dùng cho demo khi chưa có tài khoản VNPay thật.");

        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isEmpty() || res.get() != ButtonType.OK) return;

        markAuctionPaid("Mô phỏng");
    }

    /**
     * Đặt trạng thái Auction thành PAID và quay về màn hình chính.
     *
     * @param method tên phương thức thanh toán dùng để log (VNPay / Mô phỏng)
     */
    private void markAuctionPaid(String method) {
        auction.setStatus(AuctionStatus.PAID);
        lblStatus.setText("Thanh toán thành công qua " + method
                + ". Phiên đã chuyển sang trạng thái ĐÃ THANH TOÁN.");

        Alert info = new Alert(Alert.AlertType.INFORMATION);
        info.setTitle("Thanh toán thành công");
        info.setHeaderText("Cảm ơn bạn đã thanh toán!");
        info.setContentText("Mã phiên: " + shortId(auction.getAuctionId())
                + "\nSố tiền: " + String.format("%,.0f VNĐ", amountToPay)
                + "\nPhương thức: " + method);
        info.showAndWait();

        backToMain();
    }

    /**
     * Huỷ thao tác thanh toán và quay về màn hình chính.
     */
    @FXML
    private void handleCancel() {
        backToMain();
    }

    /**
     * Tải lại {@code main.fxml} và chuyển scene về màn hình chính, giữ nguyên
     * {@link User} hiện tại và trạng thái cửa sổ (fullscreen/maximize).
     */
    private void backToMain() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
            Parent root = loader.load();

            MainController main = loader.getController();
            if (currentUser != null) main.setCurrentUser(currentUser);

            Stage stage = (Stage) btnPay.getScene().getWindow();
            stage.setTitle("Auction System");

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblStatus.setText("Không quay lại được màn hình chính: " + e.getMessage());
        }
    }

    /**
     * Rút gọn id UUID còn 8 ký tự đầu cho dễ đọc khi hiển thị/đưa vào nội dung
     * thanh toán.
     *
     * @param id id gốc; có thể {@code null}
     * @return chuỗi rút gọn, hoặc {@code ""} nếu đầu vào {@code null}
     */
    private String shortId(String id) {
        if (id == null) return "";
        return id.length() > 8 ? id.substring(0, 8) : id;
    }
}
