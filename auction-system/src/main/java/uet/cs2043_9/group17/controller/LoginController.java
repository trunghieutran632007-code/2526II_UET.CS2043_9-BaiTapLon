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
import uet.cs2043_9.group17.User;
import uet.cs2043_9.group17.controller.MainController;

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
    private void handleLogin() {
        String username = txtUsername.getText().trim();
        String password = txtPassword.getText().trim();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Vui lòng nhập đầy đủ thông tin!");
            return;
        }

        User user = DatabaseController.validateLogin(username, password);

        if (user != null) {
            try {
                goToMainScreen(user);
            } catch (Exception e) {
                e.printStackTrace();
                showError("Không thể mở màn hình chính!");
            }
        } else {
            showError("Sai username hoặc mật khẩu!");
        }
    }

    private void goToMainScreen(User user) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
        Parent root = loader.load();

        // Truyền user sang MainController
        MainController mainController = loader.getController();
        mainController.setCurrentUser(user);

        Stage stage = (Stage) txtUsername.getScene().getWindow();
        stage.setScene(new Scene(root));
        stage.setTitle("Auction System - Trang chủ");
        stage.show();
    }
}