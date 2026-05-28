package uet.cs2043_9.group17.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
import java.time.LocalDateTime;


/**
 * Lớp khởi chạy chính của ứng dụng đấu giá.
 * <p>
 * Lớp này kế thừa {@link Application} của JavaFX, đóng vai trò là điểm vào (entry point)
 * cho toàn bộ ứng dụng. Khi chạy, ứng dụng sẽ tải giao diện đăng nhập từ file FXML
 * và hiển thị cửa sổ đầu tiên cho người dùng.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class Main extends Application {

    /**
     * Phương thức {@code main} - điểm vào của chương trình Java.
     * <p>
     * Phương thức này được JVM gọi đầu tiên khi chạy ứng dụng.
     * Nó gọi {@link Application#launch(String...)} để khởi tạo
     * vòng đời JavaFX và sau đó tự động gọi tới {@link #start(Stage)}.
     * </p>
     *
     * @param args các tham số dòng lệnh được truyền vào khi chạy chương trình
     */
    public static void main(String[] args) {
         launch(args);
    }

    /**
     * Phương thức được JavaFX gọi tự động sau khi nền tảng đã khởi tạo xong.
     * <p>
     * Đây là nơi thiết lập cửa sổ chính (Stage) của ứng dụng:
     * tải giao diện đăng nhập từ file {@code /fxml/login.fxml},
     * gắn vào Scene và hiển thị cửa sổ.
     * </p>
     *
     * @param stage cửa sổ chính được JavaFX cung cấp sẵn
     * @throws Exception nếu không thể tải file FXML hoặc khởi tạo giao diện
     */
    @Override
    public void start(Stage stage) throws Exception {
        Image icon = new Image(getClass().getResourceAsStream("/img/logo.png"));
        stage.getIcons().add(icon);
        Parent root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));;
        stage.setScene(new Scene(root));
        stage.setTitle("Auction System - Đăng nhập");
        stage.setResizable(false);      // login là dialog: không cho resize
        stage.show();
    }

}

