package uet.cs2043_9.group17.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import uet.cs2043_9.group17.model.entity.AuctionStatus;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public class CardController {

    @FXML private ImageView imgProduct;
    @FXML private Label lblItemName;
    @FXML private Label lblDescription;
    @FXML private Label lblStartPrice;
    @FXML private Label lblAuctionTime;
    @FXML private Label lblCountdown;
    @FXML private Button btnViewDetail;

    /**
     * Gán dữ liệu vào card.
     */
    public void setData(MainController.AuctionRow row, MainController mainCtrl) {
        // Ảnh
        if (row.imageUrl() != null && !row.imageUrl().isBlank()) {
            try {
                imgProduct.setImage(new Image(row.imageUrl(), 180, 120, true, true, true));
            } catch (Exception e) {
                // Nếu load ảnh thất bại, để trống
            }
        }

        // Tên vật phẩm
        lblItemName.setText(row.itemName());

        // Giá
        lblStartPrice.setText(String.format("%,.0f đ", row.startPrice()));

        // Thời gian
        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        lblAuctionTime.setText(row.endTime().format(fmt));

        // Countdown
        long hoursLeft = ChronoUnit.HOURS.between(LocalDateTime.now(), row.endTime());
        long minutesLeft = ChronoUnit.MINUTES.between(LocalDateTime.now(), row.endTime()) % 60;
        lblCountdown.setText(hoursLeft + " giờ " + minutesLeft + " phút");

        // Nút xem chi tiết
        btnViewDetail.setOnAction(e -> mainCtrl.handleViewAuction(row));
    }
}