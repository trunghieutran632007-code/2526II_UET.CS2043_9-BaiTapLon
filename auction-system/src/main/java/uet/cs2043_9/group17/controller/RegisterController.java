package uet.cs2043_9.group17.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import uet.cs2043_9.group17.User;

import java.io.IOException;
import java.time.LocalDateTime;

public class RegisterController {
    private Stage stage;
    private Scene scene;
    private Parent root;
    @FXML
    private void handleButtonClick(ActionEvent event) throws IOException {
        //AddToDataBase();
        //Login(event);
    }
    /*private void handleRegister() throws Exception {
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

            // chuyển sang màn hình chính sau khi có
            // goToMainScreen();

        } else {
            lblError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12px;");
            lblError.setText("Sai username hoặc mật khẩu!");
        }
    }
    public void Login(MouseEvent event) throws IOException {
        root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
        stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(root));
        stage.show();
    }
     */
}
