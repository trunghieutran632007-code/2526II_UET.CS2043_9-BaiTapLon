package uet.cs2043_9.group17.controller;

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

import java.io.IOException;

public class LoginController {

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;

    private Stage stage;
    private Scene scene;
    private Parent root;

    public void Register(MouseEvent event) throws IOException {
        root = FXMLLoader.load(getClass().getResource("/fxml/register.fxml"));
        stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(root));
        stage.show();
    }

    @FXML
    private void handleLogin() throws Exception {
        String username = txtUsername.getText().trim();
        String password = txtPassword.getText().trim();

        // Kiểm tra trống
        if (username.isEmpty() || password.isEmpty()) {
            lblError.setText("Vui lòng nhập đầy đủ thông tin!");
            return;
        }

        // Tạm thời hardcode để test — sau này kết nối service thật
        if (username.equals("admin") && password.equals("1234")) {
            lblError.setStyle("-fx-text-fill: #27ae60; -fx-font-size: 12px;");
            lblError.setText("Đăng nhập thành công!");

            // TODO: chuyển sang màn hình chính sau khi có
            // goToMainScreen();

        } else {
            lblError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12px;");
            lblError.setText("Sai username hoặc mật khẩu!");
        }
    }

    // Sẽ dùng sau khi có màn hình chính
    private void goToMainScreen() throws Exception {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/fxml/main.fxml")
        );
        Parent root = loader.load();
        Stage stage = (Stage) txtUsername.getScene().getWindow();
        stage.setScene(new Scene(root));
        stage.setTitle("Auction System - Trang chủ");
    }
}