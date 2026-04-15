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
//import sun.awt.windows.WTextComponentPeer;
import uet.cs2043_9.group17.User;

import javax.sql.DataSource;
import java.io.IOException;
import java.sql.*;
import java.time.LocalDateTime;

public class RegisterController {
    String url = "jdbc:mysql://localhost:3306/my_app";
    String users = "root";

    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private TextField txtUserRealName;
    @FXML private TextField txtEmail;
    private Stage stage;
    private Scene scene;
    private Parent root;
    @FXML
    private void handleButtonClick(ActionEvent event) throws IOException {
        //AddToDataBase();
        //Login(event);
    }
    @FXML
    private void handleRegister() throws Exception {
        String username = txtUsername.getText().trim();
        String password = txtPassword.getText().trim();
        String realname = txtUserRealName.getText().trim();
        String email = txtEmail.getText().trim();
        // Kiểm tra trống
        if (username.isEmpty() || password.isEmpty() || realname.isEmpty() || email.isEmpty()) {
            lblError.setText("Vui lòng nhập đầy đủ thông tin!");
            return;
        }
        if (isUsernameExists(username)){
            lblError.setText("Tên đăng nhập đã có người sử dụng");
            return;
        }
        if (isEmailExists(email)){
            lblError.setText("Email đã được sử dụng");
            return;
        }
    }
    public void Login(MouseEvent event) throws IOException {
        root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
        stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
        stage.setScene(new Scene(root));
        stage.show();
    }
    
    //TODO: phần code dưới này là để check các thông tin với database
    //kiểm tra username có tồn tại hay chưa
    public boolean isUsernameExists(String username) {
        String sql = "SELECT COUNT(*) FROM users WHERE username = ?";
        try (Connection conn = DriverManager.getConnection(url, users, "");
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, username);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1) > 0; // Nếu > 0 là đã tồn tại
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    //kiểm tra email đã được sử dụng hay chưa
    public boolean isEmailExists(String email) {
        String sql = "SELECT COUNT(*) FROM users WHERE email = ?";
        try (Connection conn = DriverManager.getConnection(url, users, "");
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, email);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1) > 0; // Nếu > 0 là đã tồn tại
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }
}
