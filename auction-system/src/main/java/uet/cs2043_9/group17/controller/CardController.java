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

/**
 * Lớp điều khiển cho một thẻ (card) phiên đấu giá trên màn hình chính.
 * <p>
 * Mỗi instance gắn với một file {@code card.fxml} đã được nạp bởi
 * {@link MainController}. Chịu trách nhiệm: nạp ảnh sản phẩm (kèm placeholder
 * khi không có/lỗi ảnh), định dạng giá tiền, khoảng thời gian, đếm ngược thời
 * gian còn lại, tô màu pill trạng thái và gắn sự kiện cho nút "Xem chi tiết".
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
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

    /** Định dạng ngày-giờ chung cho thời điểm bắt đầu / kết thúc phiên. */
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Đổ dữ liệu phiên đấu giá vào các thành phần trên card và gắn sự kiện cho
     * nút "Xem chi tiết".
     *
     * @param row      dữ liệu phiên đấu giá cần hiển thị
     * @param mainCtrl tham chiếu tới {@link MainController} để chuyển sang
     *                 màn hình chi tiết khi nhấn nút
     */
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

    /**
     * Nạp ảnh sản phẩm từ URL (HTTP hoặc {@code file://}) theo cơ chế
     * background loading của JavaFX.
     * <p>
     * Nếu URL rỗng hoặc lỗi tải, hiển thị label "Không có ảnh" thay thế.
     * </p>
     *
     * @param url URL ảnh, có thể {@code null} hoặc rỗng
     */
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

    /**
     * Ẩn/hiện label "Không có ảnh", đồng thời gỡ nó khỏi layout khi ẩn để
     * không chiếm khoảng trắng phía trên ảnh.
     *
     * @param visible {@code true} để hiển thị placeholder
     */
    private void setPlaceholderVisible(boolean visible) {
        lblImagePlaceholder.setVisible(visible);
        lblImagePlaceholder.setManaged(visible);
    }

    /**
     * Định dạng khoảng thời gian diễn ra phiên đấu giá để hiển thị trên card.
     * <p>
     * Linh hoạt theo dữ liệu có sẵn: chỉ có giờ kết thúc thì hiện "Kết thúc:";
     * chỉ có giờ bắt đầu thì hiện "Bắt đầu:"; có đủ thì hiện cả hai.
     * </p>
     *
     * @param startTime thời điểm bắt đầu, có thể {@code null}
     * @param endTime   thời điểm kết thúc, có thể {@code null}
     * @return chuỗi đã được định dạng theo {@code dd/MM/yyyy HH:mm}
     */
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

    /**
     * Tính chuỗi đếm ngược thời gian còn lại tới khi phiên kết thúc.
     * <p>
     * Với phiên đã FINISHED/PAID/CANCELED, trả về thông báo tương ứng thay vì
     * đếm ngược. Hiển thị theo đơn vị lớn nhất khả dụng: "X ngày Y giờ",
     * "X giờ Y phút" hoặc "X phút" (tối thiểu 1 phút để tránh hiện "0 phút").
     * </p>
     *
     * @param status  trạng thái hiện tại của phiên đấu giá
     * @param endTime thời điểm kết thúc dự kiến, có thể {@code null}
     * @return chuỗi mô tả thời gian còn lại để hiển thị trên card
     */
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

    /**
     * Sinh chuỗi CSS inline cho pill trạng thái trên card.
     * <p>
     * Màu nền được chọn theo trạng thái: xám (OPEN), xanh lá (RUNNING),
     * xanh dương (FINISHED), xanh teal (PAID), đỏ (CANCELED). Pill có bo tròn
     * lớn (radius 999) để có dạng viên thuốc.
     * </p>
     *
     * @param status trạng thái phiên đấu giá
     * @return chuỗi CSS để truyền cho {@link Label#setStyle(String)}
     */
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
