package uet.cs2043_9.group17.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import uet.cs2043_9.group17.model.entity.AuctionStatus;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class CardController {

    @FXML private ImageView imgProduct;
    @FXML private Label lblImagePlaceholder;
    @FXML private Label lblStatus;
    @FXML private Label lblBidCount;
    @FXML private Label lblItemName;
    @FXML private Label lblCategory;
    @FXML private Label lblCurrentPrice;
    @FXML private Label lblAuctionTime;
    @FXML private Label lblCountdown;
    @FXML private Label lblLeader;
    @FXML private Button btnViewDetail;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public void setData(MainController.AuctionRow row, MainController mainCtrl) {
        loadImage(row.imageUrl());
        lblStatus.setText(MainController.statusLabel(row.status()));
        lblStatus.setStyle(statusStyle(row.status()));
        lblBidCount.setText(row.bidCount() + " lượt đặt giá");
        lblItemName.setText(row.itemName());
        lblCategory.setText(row.category());
        lblCurrentPrice.setText(String.format("%,.0f đ", row.currentPrice()));
        lblAuctionTime.setText(formatTimeRange(row.startTime(), row.endTime()));
        lblCountdown.setText(formatCountdown(row.status(), row.endTime()));
        lblLeader.setText(row.currentLeaderUsername().isBlank()
                ? "Chưa có người dẫn đầu"
                : "Dẫn đầu: " + row.currentLeaderUsername());
        btnViewDetail.setOnAction(e -> mainCtrl.handleViewAuction(row));
    }

    private void loadImage(String url) {
        imgProduct.setImage(null);
        setPlaceholderVisible(true);

        if (url == null || url.isBlank()) {
            return;
        }

        Image image = new Image(url, 520, 320, true, true, true);
        image.errorProperty().addListener((obs, wasError, isError) -> {
            if (isError) {
                imgProduct.setImage(null);
                setPlaceholderVisible(true);
            }
        });

        if (!image.isError()) {
            imgProduct.setImage(image);
            setPlaceholderVisible(false);
        }
    }

    private void setPlaceholderVisible(boolean visible) {
        lblImagePlaceholder.setVisible(visible);
        lblImagePlaceholder.setManaged(visible);
    }

    private String formatTimeRange(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null && endTime == null) {
            return "Chưa có lịch";
        }
        if (startTime == null) {
            return "Kết thúc: " + endTime.format(FMT);
        }
        if (endTime == null) {
            return "Bắt đầu: " + startTime.format(FMT);
        }
        return startTime.format(FMT) + " - " + endTime.format(FMT);
    }

    private String formatCountdown(AuctionStatus status, LocalDateTime endTime) {
        if (status == AuctionStatus.FINISHED || status == AuctionStatus.PAID) {
            return "Đã kết thúc";
        }
        if (status == AuctionStatus.CANCELED) {
            return "Đã hủy";
        }
        if (endTime == null) {
            return "Chưa xác định";
        }

        Duration remaining = Duration.between(LocalDateTime.now(), endTime);
        if (remaining.isZero() || remaining.isNegative()) {
            return "Đã hết thời gian";
        }

        long days = remaining.toDays();
        long hours = remaining.toHoursPart();
        long minutes = remaining.toMinutesPart();

        if (days > 0) {
            return days + " ngày " + hours + " giờ";
        }
        if (remaining.toHours() > 0) {
            return remaining.toHours() + " giờ " + minutes + " phút";
        }
        return Math.max(1, minutes) + " phút";
    }

    private String statusStyle(AuctionStatus status) {
        String color = switch (status) {
            case OPEN -> "#6b7280";
            case RUNNING -> "#15803d";
            case FINISHED -> "#1d4ed8";
            case PAID -> "#0f766e";
            case CANCELED -> "#b91c1c";
        };
        return "-fx-background-color: " + color + ";"
                + "-fx-text-fill: white;"
                + "-fx-font-size: 11px;"
                + "-fx-font-weight: bold;"
                + "-fx-padding: 4 8;"
                + "-fx-background-radius: 999;";
    }
}
