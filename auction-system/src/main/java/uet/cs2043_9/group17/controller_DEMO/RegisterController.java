// auction-system/src/main/java/uet/cs2043_9/group17/controller/RegisterController.java
package uet.cs2043_9.group17.controller_DEMO;

import javafx.animation.PauseTransition;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.util.Duration;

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
    @FXML private TextField txtUserRealName;
    @FXML private TextField txtEmail;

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
        String realname = txtUserRealName.getText().trim();
        String email = txtEmail.getText().trim();

        if (username.isEmpty() || password.isEmpty() || realname.isEmpty() || email.isEmpty()) {
            showError("Vui lòng nhập đầy đủ thông tin!");
            return;
        }

        DatabaseController db = DatabaseController.getInstance();

        if (db.usernameExists(username)) {
            showError("Tên đăng nhập đã có người sử dụng!");
            return;
        }
        if (db.emailExists(email)) {
            showError("Email đã được sử dụng!");
            return;
        }

        boolean success = db.insertUser(username, email, password, "BIDDER");

        if (success) {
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
        } else {
            showError("Đăng ký thất bại, vui lòng thử lại!");
        }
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
}