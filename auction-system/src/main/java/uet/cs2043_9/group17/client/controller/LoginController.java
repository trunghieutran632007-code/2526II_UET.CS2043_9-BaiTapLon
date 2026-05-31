// auction-system/src/main/java/uet/cs2043_9/group17/controller/LoginController.java
package uet.cs2043_9.group17.client.controller;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.stage.Screen;
import javafx.stage.Stage;
import uet.cs2043_9.group17.client.net.ApiClient;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;

/**
 * Lớp điều khiển giao diện đăng nhập.
 * <p>
 * Xử lý logic đăng nhập người dùng, bao gồm xác thực thông tin
 * và điều hướng đến màn hình chính hoặc màn hình đăng ký.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class LoginController {

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private TextField txtPasswordVisible;
    @FXML private Button btnTogglePassword;

    private boolean isPasswordVisible = false;

    private Stage stage;
    private Parent root;

    /**
     * Chuyển hướng đến màn hình đăng ký khi người dùng nhấn vào liên kết đăng ký.
     *
     * @param event sự kiện chuột khi nhấn vào liên kết
     * @throws IOException nếu không thể tải file FXML đăng ký
     */
    public void Register(MouseEvent event) throws IOException {
        root = FXMLLoader.load(getClass().getResource("/fxml/register.fxml"));;
        stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setTitle("Auction System - Đăng ký");
        stage.setResizable(false);      // register là dialog: không cho resize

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
     * Xử lý sự kiện đăng nhập khi người dùng nhấn nút "Đăng nhập".
     * <p>
     * Gọi REST {@code POST /auth/login} qua {@link ApiClient}. Khi thành công,
     * {@code ApiClient} đã tự lưu token; controller chỉ cần map DTO → User entity
     * và chuyển scene.
     * </p>
     *
     * @throws IOException nếu không thể tải file FXML màn hình chính
     */
    @FXML
    private void handleLogin() throws IOException {
        String username = txtUsername.getText().trim();
        String password = isPasswordVisible ? txtPasswordVisible.getText() : txtPassword.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Vui lòng nhập đầy đủ thông tin!");
            return;
        }

        try {
            // gọi getInstance() để toàn app chỉ có 1 ApiClient duy nhất (Singleton)
            //.login(username, password) - gọi REST đến server
            Dto.LoginResponse resp = ApiClient.getInstance().login(username, password);
            User user = DatabaseController.toUserEntity(resp.user());
            if (user == null) {
                showError("Server trả về user rỗng.");
                return;
            }
            goToMainScreen(user);
        } catch (ApiClient.ApiException e) {
            if (e.status() == 401) {
                showError("Sai username hoặc mật khẩu!");
            } else if ("NETWORK".equals(e.code())) {
                showError("Không kết nối được server (http://localhost:7070).");
            } else {
                showError("Đăng nhập thất bại: " + e.getMessage());
            }
        }
    }

    /**
     * Hiển thị thông báo lỗi với màu đỏ trên giao diện đăng nhập.
     *
     * @param msg nội dung thông báo lỗi cần hiển thị
     */
    private void showError(String msg) {
        lblError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12px;");
        lblError.setText(msg);
    }

    /**
     * Chuyển sang màn hình chính sau khi người dùng đăng nhập thành công.
     * <p>
     * Tải file FXML chính, truyền đối tượng người dùng vào {@link MainController},
     * và cập nhật tiêu đề cửa sổ.
     * </p>
     *
     * @param user đối tượng {@link User} đã đăng nhập
     * @throws IOException nếu không thể tải file FXML màn hình chính
     */
    private void goToMainScreen(User user) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
        Parent root = loader.load();

        MainController mainController = loader.getController();
        mainController.setCurrentUser(user);

        Stage stage = (Stage) txtUsername.getScene().getWindow();
        stage.setTitle("Auction System - Trang chủ");
        stage.setResizable(true);       // main là màn hình chính: cho phép resize/maximize/full-screen

        if (stage.isFullScreen() || stage.isMaximized()) {
            // Đang full-screen/maximized: chỉ đổi root để giữ nguyên trạng thái cửa sổ (tránh giật trên macOS)
            stage.getScene().setRoot(root);
        } else {
            stage.setScene(new Scene(root));
            stage.sizeToScene();        // co/giãn cửa sổ khớp với prefSize của FXML mới
            stage.centerOnScreen();     // căn giữa cửa sổ trên màn hình
        }

        // Màn hình chính có bảng nhiều cột — phóng to cho mọi role.
        // Trên macOS, setMaximized() gọi ngay sau setResizable()/setScene() bị Cocoa bỏ qua,
        // nên defer qua Platform.runLater và set bounds thủ công theo Screen.getVisualBounds()
        // làm fallback (cũng hoạt động đúng trên Windows/Linux).
        Platform.runLater(() -> {
            Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
            stage.setX(bounds.getMinX());
            stage.setY(bounds.getMinY());
            stage.setWidth(bounds.getWidth());
            stage.setHeight(bounds.getHeight());
            stage.setMaximized(true);
        });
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
     * Bật/tắt chế độ hiển thị mật khẩu dưới dạng văn bản thường.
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