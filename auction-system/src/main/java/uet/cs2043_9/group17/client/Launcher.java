package uet.cs2043_9.group17.client;

/**
 * Entry point thật khi chạy JavaFX client bằng classpath (không dùng module-path).
 * <p>
 * <b>Tại sao cần class này?</b> JavaFX runtime check: nếu lớp main kế thừa
 * {@link javafx.application.Application} mà các module {@code javafx.*} không
 * được khai báo trên module-path, JVM sẽ refuse với lỗi
 * "JavaFX runtime components are missing". Đây là check bảo mật cố ý
 * của JavaFX, không phải bug.
 * </p>
 * <p>
 * <b>Workaround:</b> Đặt entry point ở một class KHÔNG kế thừa
 * {@code Application}, rồi class này gọi {@link Main#main(String[])}. Khi JVM
 * load {@code Launcher} thấy nó không phải {@code Application}, nó không kích
 * hoạt check trên — và {@code Main.launch()} có thể boot JavaFX bình thường từ
 * trong classpath.
 * </p>
 * <p>
 * Đây là pattern chuẩn industry cho fat JAR JavaFX (IntelliJ JavaFX template,
 * Gluon Substrate, Spring Boot Initializr đều dùng).
 * </p>
 */
public class Launcher {

    public static void main(String[] args) {
        Main.main(args);
    }
}
