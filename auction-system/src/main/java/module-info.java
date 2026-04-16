module uet.cs2043_9.group17 {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires java.sql;
    requires jbcrypt;
    opens uet.cs2043_9.group17 to javafx.fxml;
    opens uet.cs2043_9.group17.controller to javafx.fxml;
    exports uet.cs2043_9.group17;
}