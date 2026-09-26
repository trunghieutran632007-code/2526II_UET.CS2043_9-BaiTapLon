module uet.cs2043_9.group17 {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop;
    requires java.sql;
    requires java.net.http;
    requires jdk.httpserver;
    requires jbcrypt;
    requires com.google.gson;
    requires java.logging;

    // MySQL driver is loaded via automatic module (don't require explicitly)

    opens uet.cs2043_9.group17.client to javafx.fxml;
    exports uet.cs2043_9.group17.client.controller;
    opens uet.cs2043_9.group17.client.controller to javafx.fxml;
    exports uet.cs2043_9.group17.client;
    exports uet.cs2043_9.group17.model.entity;
    opens uet.cs2043_9.group17.model.entity to javafx.fxml;
    exports uet.cs2043_9.group17.observer;
    opens uet.cs2043_9.group17.observer to javafx.fxml;
    exports uet.cs2043_9.group17.factory;
    opens uet.cs2043_9.group17.factory to javafx.fxml;
    exports uet.cs2043_9.group17.payment;
    opens uet.cs2043_9.group17.payment to javafx.fxml;
    // Gson cần reflection vào các record DTO khi chạy trên module path (vd khi Maven chạy test)
    opens uet.cs2043_9.group17.server.util to com.google.gson;
}