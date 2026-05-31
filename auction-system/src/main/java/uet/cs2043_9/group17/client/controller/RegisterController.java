// auction-system/src/main/java/uet/cs2043_9/group17/controller/RegisterController.java
package uet.cs2043_9.group17.client.controller;

import javafx.animation.PauseTransition;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.util.Duration;
import uet.cs2043_9.group17.client.net.ApiClient;

import java.io.IOException;


/**
 * Lớp điều khiển giao diện đăng ký tài khoản.
 * <p>
 * Xử lý logic đăng ký người dùng mới, bao gồm kiểm tra dữ liệu nhập vào,
 * kiểm tra trùng lặp tên đăng nhập/email, và lưu tài khoản vào cơ sở dữ liệu.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class RegisterController {

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private TextField txtEmail;
    @FXML private ComboBox<String> cmbRole;
    @FXML private TextField txtPasswordVisible;
    @FXML private Button btnTogglePassword;

    private boolean isPasswordVisible = false;

    private Stage stage;
    private Parent root;

    /**
     * Phương thức xử lý sự kiện chung cho các nút (chưa được triển khai).
     *
     * @param event sự kiện hành động được kích hoạt
     * @throws IOException nếu có lỗi I/O xảy ra trong quá trình xử lý
     */
    @FXML
    private void handleButtonClick(ActionEvent event) throws IOException { }

    /**
     * Xử lý sự kiện đăng ký khi người dùng nhấn nút "Đăng ký".
     * <p>
     * Kiểm tra dữ liệu nhập vào, xác minh tên đăng nhập và email chưa được sử dụng,
     * sau đó thêm người dùng mới với vai trò mặc định là BIDDER.
     * </p>
     */
    @FXML
    private void handleRegister() {
        String username = txtUsername.getText().trim();
        String password = txtPassword.getText().trim();
        String email = txtEmail.getText().trim();
        String role = cmbRole.getValue();

        if (username.isEmpty() || password.isEmpty() || email.isEmpty()) {
            showError("Vui lòng nhập đầy đủ thông tin!");
            return;
        }
        if (!email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            showError("Email không hợp lệ!");
            return;
        }
        if (password.length() < 6) {
            showError("Mật khẩu phải có ít nhất 6 ký tự!");
            return;
        }
        if (role == null || (!"BIDDER".equals(role) && !"SELLER".equals(role))) {
            showError("Vui lòng chọn vai trò BIDDER hoặc SELLER.");
            return;
        }

        try {
            ApiClient.getInstance().register(username, email, password, role);
        } catch (ApiClient.ApiException e) {
            // Server đã validate trùng username/email và trả 409 USERNAME_TAKEN/EMAIL_TAKEN.
            String code = e.code();
            if ("USERNAME_TAKEN".equals(code)) {
                showError("Tên đăng nhập đã có người sử dụng!");
            } else if ("EMAIL_TAKEN".equals(code)) {
                showError("Email đã được sử dụng!");
            } else if ("NETWORK".equals(code)) {
                showError("Không kết nối được server. Vui lòng thử lại.");
            } else {
                showError("Đăng ký thất bại: " + e.getMessage());
            }
            return;
        }

        lblError.setStyle("-fx-text-fill: #27ae60; -fx-font-size: 12px;");
        lblError.setText("Đăng ký thành công! Mời bạn đăng nhập.");

        // Dùng PauseTransition để tránh block EDT
        PauseTransition pause = new PauseTransition(Duration.seconds(2));
        pause.setOnFinished(event -> {
            try {
                Login();
            } catch (IOException e) {
                showError("Lỗi: Không thể tải màn hình đăng nhập!");
            }
        });
        pause.play();
    }

    /**
     * Chuyển hướng về màn hình đăng nhập khi người dùng nhấn vào liên kết đăng nhập.
     *
     * @throws IOException nếu không thể tải file FXML đăng nhập
     */
    public void Login() throws IOException {
        root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
        stage = (Stage) txtUsername.getScene().getWindow();
        stage.setTitle("Auction System - Đăng nhập");
        stage.setResizable(false);      // login là dialog: không cho resize

        if (stage.isFullScreen() || stage.isMaximized()) {
            // Đang full-screen/maximized: chỉ đổi root để giữ nguyên trạng thái cửa sổ (tránh giật trên macOS)
            stage.getScene().setRoot(root);
        } else {
            stage.setScene(new Scene(root));
            stage.sizeToScene();        // co/giãn cửa sổ khớp với prefSize của FXML mới
            stage.centerOnScreen();     // căn giữa cửa sổ trên màn hình
        }
    }

    /**
     * Hiển thị thông báo lỗi với màu đỏ trên giao diện đăng ký.
     *
     * @param msg nội dung thông báo lỗi cần hiển thị
     */
    private void showError(String msg) {
        lblError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12px;");
        lblError.setText(msg);
    }

    /**
     * Khởi tạo controller sau khi FXML được nạp.
     * <p>
     * Gắn handler cho nút bật/tắt hiển thị mật khẩu và đăng ký listener
     * trên {@code txtPassword} để tự ẩn/hiện nút mắt khi ô mật khẩu rỗng
     * hoặc có nội dung.
     * </p>
     */
    @FXML
    public void initialize() {
        // ⭐ QUAN TRỌNG: Xóa listener cũ, set OnAction trực tiếp
        btnTogglePassword.setOnAction(event -> handleTogglePassword());

        // Khi người dùng nhập vào PasswordField → hiển thị button
        txtPassword.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal.isEmpty()) {
                // Xóa hết → ẩn button + reset
                btnTogglePassword.setVisible(false);
                btnTogglePassword.setManaged(false);
                isPasswordVisible = false;
                txtPassword.setVisible(true);
                txtPassword.setManaged(true);
                txtPasswordVisible.setVisible(false);
                txtPasswordVisible.setManaged(false);
                btnTogglePassword.setText("👁️");
            } else {
                // Có ký tự → hiển thị button
                btnTogglePassword.setVisible(true);
                btnTogglePassword.setManaged(true);
            }
        });
    }

    /**
     * Bật/tắt chế độ hiển thị mật khẩu dưới dạng văn bản thường trên form đăng ký.
     * <p>
     * Khi đang ẩn, chuyển sang hiện {@code txtPasswordVisible} (TextField) và
     * đồng bộ giá trị từ {@code txtPassword}; khi đang hiện, đảo lại.
     * Đổi icon nút giữa {@code 👁️} (đang ẩn) và {@code 🙈} (đang hiện).
     * </p>
     */
    @FXML
    private void handleTogglePassword() {
        if (isPasswordVisible) {
            // Ẩn mật khẩu (hiển thị password dots)
            txtPassword.setVisible(true);
            txtPassword.setManaged(true);
            txtPasswordVisible.setVisible(false);
            txtPasswordVisible.setManaged(false);
            btnTogglePassword.setText("👁️");
            isPasswordVisible = false;
        } else {
            // Hiển thị mật khẩu (hiển thị text rõ)
            txtPasswordVisible.setText(txtPassword.getText());
            txtPassword.setVisible(false);
            txtPassword.setManaged(false);
            txtPasswordVisible.setVisible(true);
            txtPasswordVisible.setManaged(true);
            btnTogglePassword.setText("🙈");
            isPasswordVisible = true;

            // Đồng bộ: khi nhập vào TextField → cập nhật PasswordField
            txtPasswordVisible.textProperty().addListener((obs, oldVal, newVal) -> {
                txtPassword.setText(newVal);
            });
        }
    }
}