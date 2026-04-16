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
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.sql.*;

public class LoginController {
    String url = "jdbc:mysql://localhost:3306/my_app";
    String users = "root";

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
        if (CheckAccount(username, hashPassword(password))) {
            lblError.setStyle("-fx-text-fill: #27ae60; -fx-font-size: 12px;");
            lblError.setText("Đăng nhập thành công!");

            // TODO: chuyển sang màn hình chính sau khi có
            // goToMainScreen();

        } else {
            lblError.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12px;");
            lblError.setText("Sai username hoặc mật khẩu!");
        }
    }
    //TODO: đang bug
    public boolean CheckAccount(String username, String password){
        String sql = "SELECT password FROM users WHERE username = ?";
        try (Connection conn = DriverManager.getConnection(url, users, "");
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                String hashedInDB = rs.getString("password");
                if (BCrypt.checkpw(password, hashedInDB)) {
                    System.out.println("Đăng nhập thành công!");
                    return true;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }
    public String hashPassword(String plainTextPassword) {
        // gensalt() tạo ra một "muối" ngẫu nhiên để trộn vào mật khẩu
        // Kết quả sẽ có dạng như: $2a$10$vI8...
        return BCrypt.hashpw(plainTextPassword, BCrypt.gensalt());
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