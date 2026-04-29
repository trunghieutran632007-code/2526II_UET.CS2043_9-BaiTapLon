// auction-system/src/main/java/uet/cs2043_9/group17/controller/RegisterController.java
package uet.cs2043_9.group17.controller;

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

import java.io.IOException;

public class RegisterController {

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private TextField txtUserRealName;
    @FXML private TextField txtEmail;

    private Stage stage;
    private Parent root;

    @FXML
    private void handleButtonClick(ActionEvent event) throws IOException { }

    @FXML
    private void handleRegister() throws IOException {
        String username = txtUsername.getText().trim();
        String password = txtPassword.getText().trim();
        String realname = txtUserRealName.getText().trim();
        String email = txtEmail.getText().trim();

        if (username.isEmpty() || password.isEmpty() || realname.isEmpty() || email.isEmpty()) {
            showError("Vui lòng nhập đầy đủ thông tin!");
            return;
        }

        // FIX: dùng DatabaseController thay vì tạo connection riêng
        if (DatabaseController.usernameExists(username)) {
            showError("Tên đăng nhập đã có người sử dụng!");
            return;
        }
        if (DatabaseController.emailExists(email)) {
            showError("Email đã được sử dụng!");
            return;
        }

        // FIX: đây là dòng bị thiếu trước đây — thực sự lưu user vào DB
        boolean success = DatabaseController.insertUser(username, email, password, "BIDDER");

        if (success) {
            lblError.setStyle("-fx-text-fill: #27ae60; -fx-font-size: 12px;");
            lblError.setText("Đăng ký thành công! Mời bạn đăng nhập.");
            Login();
            // TODO: tự động chuyển về màn login sau 2 giây
        } else {
            showError("Đăng ký thất bại, vui lòng thử lại!");
        }
    }

    public void Login() throws IOException {
        Parent root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));

        Stage newStage = new Stage(); // Tạo mới một sân khấu
        newStage.setScene(new Scene(root));
        newStage.show();
    }

    private void showError(String msg) {
        lblError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12px;");
        lblError.setText(msg);
    }
}