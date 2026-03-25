module org.example.demo {
    requires javafx.controls;
    requires javafx.fxml;
    opens uet.cs2043_9.group17 to javafx.fxml;
    exports uet.cs2043_9.group17;
}