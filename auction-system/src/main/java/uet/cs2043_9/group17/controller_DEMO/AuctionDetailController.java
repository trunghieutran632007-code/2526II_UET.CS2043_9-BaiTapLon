package uet.cs2043_9.group17.controller_DEMO;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import javafx.util.Duration;
import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.observer.Observer;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ResourceBundle;

/**
 * Lớp điều khiển giao diện chi tiết một phiên đấu giá.
 * <p>
 * Hiển thị đầy đủ thông tin về vật phẩm, người bán, giá hiện tại,
 * thời gian còn lại và lịch sử các lượt đặt giá. Cho phép Bidder
 * đặt giá thủ công hoặc bật Auto-bid; cho phép Seller (chủ phiên)
 * hoặc Admin chủ động đóng phiên.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class AuctionDetailController implements Initializable, Observer {

    // ===== HEADER =====
    @FXML private Label lblAuctionId;

    // ===== THÔNG TIN VẬT PHẨM =====
    @FXML private ImageView imgItem;
    @FXML private Label lblItemName;
    @FXML private Label lblCategory;
    @FXML private Label lblCondition;
    @FXML private Label lblDescription;
    @FXML private Label lblSellerName;

    // ===== BẢNG LỊCH SỬ ĐẶT GIÁ =====
    @FXML private TableView<BidRow> tableBids;
    @FXML private TableColumn<BidRow, String> colBidder;
    @FXML private TableColumn<BidRow, String> colAmount;
    @FXML private TableColumn<BidRow, String> colTime;
    @FXML private TableColumn<BidRow, String> colType;
    @FXML private TableColumn<BidRow, String> colStatus;

    // ===== BIỂU ĐỒ GIÁ REAL-TIME =====
    @FXML private LineChart<Number, Number> bidChart;
    @FXML private NumberAxis bidChartXAxis;
    @FXML private NumberAxis bidChartYAxis;
    private XYChart.Series<Number, Number> bidSeries;

    // ===== PANEL GIÁ + ĐẾM NGƯỢC =====
    @FXML private Label lblStatus;
    @FXML private Label lblCountdown;
    @FXML private Label lblEndTime;
    @FXML private Label lblStartPrice;
    @FXML private Label lblCurrentPrice;
    @FXML private Label lblCurrentLeader;
    @FXML private Label lblMinNextBid;

    // ===== Ô ĐẶT GIÁ =====
    @FXML private TextField txtBidAmount;
    @FXML private Label lblBidError;
    @FXML private Button btnPlaceBid;

    // ===== AUTO-BID =====
    @FXML private CheckBox chkAutoBid;
    @FXML private TextField txtMaxBid;
    @FXML private Button btnSaveAutoBid;

    // ===== FOOTER =====
    @FXML private Label lblFooterStatus;
    @FXML private Button btnRefresh;
    @FXML private Button btnCloseAuction;

    // ===== STATE =====
    private User currentUser;
    private Auction auction;                 // tham chiếu đến phiên thực tế (Subject) khi đã wire vào DB
    private String auctionId;
    private double startPrice;
    private double currentPrice;
    private AuctionStatus status;
    private LocalDateTime endTime;
    private double bidStep = 100_000;       // bước nhảy giá tối thiểu (VNĐ)

    private final ObservableList<BidRow> bidRows = FXCollections.observableArrayList();
    private Timeline countdownTimer;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    /**
     * Khởi tạo giao diện chi tiết phiên đấu giá.
     * <p>
     * Thiết lập các cột cho bảng lịch sử bid và tạo timer đếm ngược
     * (chưa chạy cho đến khi {@link #setAuctionId(String)} được gọi).
     * </p>
     *
     * @param url đường dẫn tài nguyên
     * @param rb  gói tài nguyên ngôn ngữ
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        setupBidTable();
        setupBidChart();
        setupCountdown();
    }

    /**
     * Nhận mã phiên đấu giá cần hiển thị.
     * <p>
     * Được gọi từ {@link MainController} khi người dùng nhấn nút "Xem"
     * trên một hàng. Sau khi nhận, controller sẽ tải dữ liệu chi tiết
     * và bắt đầu đồng hồ đếm ngược.
     * </p>
     *
     * @param auctionId mã định danh của phiên cần xem
     */
    public void setAuctionId(String auctionId) {
        this.auctionId = auctionId;
        loadAuctionDetail();
    }

    /**
     * Thiết lập người dùng hiện tại để hiển thị UI phù hợp với vai trò.
     * <p>
     * Bidder mới được phép đặt giá; Seller và Admin được phép đóng phiên.
     * </p>
     *
     * @param user đối tượng {@link User} đã đăng nhập
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        updateUIForRole();
    }

    /**
     * Gắn controller vào một phiên đấu giá thực ({@link Auction}) theo mẫu Observer.
     * <p>
     * Sau khi gọi method này, mọi thay đổi trên Auction (đặt giá mới, gia hạn,
     * đóng phiên) sẽ tự động được {@link Auction#notifyObservers()} đẩy vào
     * {@link #update(Auction)} và UI cập nhật real-time.
     * </p>
     *
     * @param auction phiên đấu giá đang xem; nếu khác null thì controller sẽ tự đăng ký Observer
     */
    public void setAuction(Auction auction) {
        // Hủy đăng ký với phiên cũ (nếu có) để tránh memory leak khi đổi phiên
        if (this.auction != null) {
            this.auction.removeObserver(this);
        }
        this.auction = auction;
        if (auction != null) {
            auction.addObserver(this);
            this.auctionId = auction.getAuctionId();
            applyAuctionState(auction);
            countdownTimer.playFromStart();
        }
    }

    /**
     * Callback Observer được gọi khi {@link Auction} phát thông báo thay đổi.
     * <p>
     * Vì {@link Auction#notifyObservers()} có thể được gọi từ scheduler thread
     * hoặc thread đang xử lý bid, nên việc cập nhật UI bắt buộc phải được
     * delegate về JavaFX Application Thread thông qua {@link Platform#runLater}.
     * </p>
     *
     * @param a phiên đấu giá vừa thay đổi (chính là {@link #auction})
     */
    @Override
    public void update(Auction a) {
        Platform.runLater(() -> applyAuctionState(a));
    }

    /**
     * Đồng bộ các label hiển thị trên UI từ trạng thái hiện tại của Auction.
     * Chỉ cập nhật phần biến động (giá, người dẫn đầu, trạng thái, endTime);
     * thông tin tĩnh (item, seller) đã được thiết lập ở {@link #loadAuctionDetail()}.
     */
    private void applyAuctionState(Auction a) {
        this.currentPrice = a.getCurrentPrice();
        this.status       = a.getStatus();
        this.endTime      = a.getEndTime();

        Bidder leader = a.getCurrentLeader();
        lblCurrentPrice .setText(String.format("%,.0f VNĐ", currentPrice));
        lblCurrentLeader.setText(leader != null ? leader.getUsername() : "Chưa có");
        lblStatus       .setText(statusLabel(status));
        applyStatusColor(status);
        if (endTime != null) {
            lblEndTime.setText("Kết thúc lúc: " + endTime.format(FMT));
        }
        lblMinNextBid.setText(String.format(
                "Giá tối thiểu cho lượt kế tiếp: %,.0f VNĐ", currentPrice + bidStep));
        txtBidAmount.setPromptText(String.format("≥ %,.0f", currentPrice + bidStep));
        rebuildChartFromBids(a.getBids());
        lblFooterStatus.setText("Cập nhật real-time từ phiên " + a.getAuctionId());
    }

    /**
     * Cập nhật trạng thái hiển thị các nút theo vai trò người dùng.
     */
    private void updateUIForRole() {
        if (currentUser == null) return;
        String role = currentUser.getRole();
        boolean isBidder = "BIDDER".equalsIgnoreCase(role);
        boolean isSeller = "SELLER".equalsIgnoreCase(role);
        boolean isAdmin  = "ADMIN".equalsIgnoreCase(role);

        // Chỉ Bidder mới được đặt giá / auto-bid
        btnPlaceBid.setDisable(!isBidder);
        chkAutoBid.setDisable(!isBidder);
        txtBidAmount.setDisable(!isBidder);

        // Seller (chủ phiên) hoặc Admin được phép đóng phiên
        btnCloseAuction.setVisible(isSeller || isAdmin);
    }

    /**
     * Khởi tạo series rỗng cho LineChart để các method khác chỉ cần append/clear data.
     * <p>
     * Mỗi điểm trên biểu đồ là {@code (lượt đặt giá #, giá triệu VNĐ)}; series được
     * tái sử dụng xuyên suốt vòng đời controller, không tạo lại để tránh flicker.
     * </p>
     */
    private void setupBidChart() {
        bidSeries = new XYChart.Series<>();
        bidSeries.setName("Giá đặt");
        bidChart.getData().add(bidSeries);
    }

    /**
     * Thêm một điểm vào biểu đồ tương ứng với lượt đặt giá vừa diễn ra.
     *
     * @param amountVnd số tiền của lượt đặt giá (VNĐ); sẽ được chia 1.000.000
     *                  để hiển thị theo đơn vị triệu VNĐ cho dễ đọc.
     */
    private void addBidPointToChart(double amountVnd) {
        int nextIdx = bidSeries.getData().size() + 1;
        bidSeries.getData().add(new XYChart.Data<>(nextIdx, amountVnd / 1_000_000.0));
    }

    /**
     * Dựng lại toàn bộ biểu đồ từ danh sách bid hiện tại của {@link Auction}.
     * <p>
     * Gọi mỗi khi nhận tín hiệu Observer để đảm bảo biểu đồ luôn khớp với
     * {@link Auction#getBids()} kể cả khi có nhiều bid về gần như đồng thời
     * mà UI chưa kịp xử lý từng cái một.
     * </p>
     */
    private void rebuildChartFromBids(List<BidTransaction> bids) {
        bidSeries.getData().clear();
        if (bids == null) return;
        for (int i = 0; i < bids.size(); i++) {
            bidSeries.getData().add(
                    new XYChart.Data<>(i + 1, bids.get(i).getAmount() / 1_000_000.0));
        }
    }

    /**
     * Thiết lập các cột cho bảng lịch sử đặt giá và định dạng dữ liệu hiển thị.
     */
    private void setupBidTable() {
        colBidder.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().bidder()));
        colAmount.setCellValueFactory(d -> new SimpleStringProperty(
                String.format("%,.0f VNĐ", d.getValue().amount())));
        colTime  .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().time().format(FMT)));
        colType  .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().type()));
        colStatus.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().status()));
        tableBids.setItems(bidRows);
    }

    /**
     * Khởi tạo timer cập nhật đồng hồ đếm ngược mỗi giây.
     * <p>
     * Timer chỉ chạy sau khi dữ liệu phiên được tải qua
     * {@link #loadAuctionDetail()} để biết được {@code endTime}.
     * </p>
     */
    private void setupCountdown() {
        countdownTimer = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateCountdown()));
        countdownTimer.setCycleCount(Animation.INDEFINITE);
    }

    /**
     * Cập nhật label đếm ngược dựa trên thời gian hiện tại và {@code endTime}.
     * Tự động dừng khi phiên đã hết giờ.
     */
    private void updateCountdown() {
        if (endTime == null) return;
        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(endTime)) {
            lblCountdown.setText("00:00:00");
            lblCountdown.setStyle(
                    "-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #999;");
            countdownTimer.stop();
            return;
        }
        long secondsLeft = java.time.Duration.between(now, endTime).getSeconds();
        long h = secondsLeft / 3600;
        long m = (secondsLeft % 3600) / 60;
        long s = secondsLeft % 60;
        lblCountdown.setText(String.format("%02d:%02d:%02d", h, m, s));
    }

    /**
     * Tải dữ liệu chi tiết của phiên đấu giá.
     * <p>
     * Hiện tại sử dụng dữ liệu mẫu để kiểm thử giao diện;
     * sẽ được thay thế bằng truy vấn cơ sở dữ liệu trong tương lai.
     * </p>
     */
    private void loadAuctionDetail() {
        // TODO: thay bằng DatabaseController.loadAuctionDetail(auctionId)
        // Dữ liệu mẫu để test giao diện
        this.startPrice   = 20_000_000;
        this.currentPrice = 22_000_000;
        this.status       = AuctionStatus.RUNNING;
        this.endTime      = LocalDateTime.now().plusMinutes(45);

        lblAuctionId   .setText(auctionId);
        lblItemName    .setText("iPhone 15 Pro Max 256GB");
        lblCategory    .setText("ELECTRONICS");
        lblCondition   .setText("Mới 99%");
        lblDescription .setText("iPhone 15 Pro Max 256GB, màu Titan tự nhiên. "
                + "Hàng chính hãng VN/A, full box, pin 100%. "
                + "Bảo hành chính hãng còn 11 tháng.");
        lblSellerName  .setText("tech_seller_01");

        lblStatus      .setText(statusLabel(status));
        applyStatusColor(status);

        lblEndTime     .setText("Kết thúc lúc: " + endTime.format(FMT));
        lblStartPrice  .setText(String.format("%,.0f VNĐ", startPrice));
        lblCurrentPrice.setText(String.format("%,.0f VNĐ", currentPrice));
        lblCurrentLeader.setText("bidder_alpha");
        lblMinNextBid  .setText(String.format(
                "Giá tối thiểu cho lượt kế tiếp: %,.0f VNĐ", currentPrice + bidStep));
        txtBidAmount   .setPromptText(String.format("≥ %,.0f", currentPrice + bidStep));
        lblBidError    .setText("");

        // Lịch sử đặt giá mẫu
        bidRows.setAll(
                new BidRow("bidder_alpha", 22_000_000, LocalDateTime.now().minusMinutes(5),
                        "Thủ công", "VALID"),
                new BidRow("bidder_beta",  21_500_000, LocalDateTime.now().minusMinutes(8),
                        "Auto", "OUTBID"),
                new BidRow("bidder_gamma", 21_000_000, LocalDateTime.now().minusMinutes(12),
                        "Thủ công", "OUTBID"),
                new BidRow("bidder_alpha", 20_500_000, LocalDateTime.now().minusMinutes(20),
                        "Thủ công", "OUTBID")
        );

        // Vẽ biểu đồ từ cũ → mới để đường giá đi lên theo trục x
        bidSeries.getData().clear();
        for (int i = bidRows.size() - 1; i >= 0; i--) {
            addBidPointToChart(bidRows.get(i).amount());
        }

        countdownTimer.playFromStart();
        lblFooterStatus.setText("Đã tải dữ liệu phiên " + auctionId);
    }

    /**
     * Xử lý sự kiện khi người dùng nhấn nút "Đặt giá".
     * <p>
     * Kiểm tra hợp lệ: số tiền phải là số, lớn hơn hoặc bằng giá hiện tại
     * cộng với bước nhảy tối thiểu, và phiên phải đang ở trạng thái RUNNING.
     * </p>
     */
    @FXML
    private void handlePlaceBid() {
        lblBidError.setText("");

        String raw = txtBidAmount.getText().trim().replace(",", "").replace(".", "");
        if (raw.isEmpty()) {
            lblBidError.setText("Vui lòng nhập số tiền.");
            return;
        }

        double amt;
        try {
            amt = Double.parseDouble(raw);
        } catch (NumberFormatException ex) {
            lblBidError.setText("Số tiền không hợp lệ.");
            return;
        }

        if (status != AuctionStatus.RUNNING) {
            lblBidError.setText("Phiên không ở trạng thái nhận bid.");
            return;
        }
        if (amt < currentPrice + bidStep) {
            lblBidError.setText(String.format(
                    "Phải đặt tối thiểu %,.0f VNĐ.", currentPrice + bidStep));
            return;
        }

        // TODO: gọi auction.placeBid(currentUser, amt) khi tích hợp DB
        currentPrice = amt;
        lblCurrentPrice.setText(String.format("%,.0f VNĐ", currentPrice));
        lblCurrentLeader.setText(currentUser != null ? currentUser.getUsername() : "bạn");
        lblMinNextBid.setText(String.format(
                "Giá tối thiểu cho lượt kế tiếp: %,.0f VNĐ", currentPrice + bidStep));

        bidRows.add(0, new BidRow(
                currentUser != null ? currentUser.getUsername() : "bạn",
                amt, LocalDateTime.now(), "Thủ công", "VALID"));
        addBidPointToChart(amt);

        txtBidAmount.clear();
        lblFooterStatus.setText(String.format("Đã đặt giá %,.0f VNĐ", amt));
    }

    /**
     * Bật/tắt khu vực nhập giá tối đa của Auto-bid theo trạng thái checkbox.
     */
    @FXML
    private void handleToggleAutoBid() {
        boolean on = chkAutoBid.isSelected();
        txtMaxBid    .setDisable(!on);
        btnSaveAutoBid.setDisable(!on);
        if (!on) {
            txtMaxBid.clear();
            lblFooterStatus.setText("Đã tắt Auto-bid.");
        }
    }

    /**
     * Lưu cấu hình Auto-bid (giá tối đa) cho người dùng hiện tại.
     */
    @FXML
    private void handleSaveAutoBid() {
        String raw = txtMaxBid.getText().trim().replace(",", "").replace(".", "");
        if (raw.isEmpty()) {
            lblFooterStatus.setText("Chưa nhập giá tối đa cho Auto-bid.");
            return;
        }
        try {
            double max = Double.parseDouble(raw);
            if (max <= currentPrice) {
                lblFooterStatus.setText("Giá tối đa phải lớn hơn giá hiện tại.");
                return;
            }
            // TODO: lưu AutoBidConfig cho currentUser + auctionId
            lblFooterStatus.setText(String.format(
                    "Đã bật Auto-bid với giá tối đa %,.0f VNĐ", max));
        } catch (NumberFormatException ex) {
            lblFooterStatus.setText("Giá tối đa không hợp lệ.");
        }
    }

    /**
     * Tải lại dữ liệu phiên (mock).
     */
    @FXML
    private void handleRefresh() {
        loadAuctionDetail();
    }

    /**
     * Đóng phiên đấu giá thủ công (chỉ Seller chủ phiên hoặc Admin được dùng).
     */
    @FXML
    private void handleCloseAuction() {
        // TODO: gọi auction.close() khi tích hợp DB
        if (countdownTimer != null) countdownTimer.stop();
        status = AuctionStatus.FINISHED;
        lblStatus.setText(statusLabel(status));
        applyStatusColor(status);
        lblCountdown.setText("ĐÃ KẾT THÚC");
        lblCountdown.setStyle(
                "-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #999;");
        btnPlaceBid .setDisable(true);
        chkAutoBid  .setDisable(true);
        txtBidAmount.setDisable(true);
        lblFooterStatus.setText("Phiên đấu giá đã được đóng.");
    }

    /**
     * Quay lại màn hình chính, đảm bảo dừng timer trước khi chuyển scene.
     *
     * @throws IOException nếu không thể tải file FXML màn hình chính
     */
    @FXML
    private void handleBack() throws IOException {
        if (countdownTimer != null) countdownTimer.stop();
        // Hủy đăng ký Observer khỏi Auction để tránh giữ tham chiếu sau khi đổi scene
        if (auction != null) {
            auction.removeObserver(this);
            auction = null;
        }

        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
        Parent root = loader.load();

        if (currentUser != null) {
            MainController main = loader.getController();
            main.setCurrentUser(currentUser);
        }

        Stage stage = (Stage) lblAuctionId.getScene().getWindow();
        stage.setTitle("Auction System - Trang chủ");
        stage.setResizable(true);       // main là màn hình chính: cho phép resize/maximize/full-screen

        if (stage.isFullScreen() || stage.isMaximized()) {
            // Đang full-screen/maximized: chỉ đổi root để giữ nguyên trạng thái cửa sổ (tránh giật trên macOS)
            stage.getScene().setRoot(root);
        } else {
            stage.setScene(new Scene(root));
            stage.sizeToScene();        // co/giãn cửa sổ khớp với prefSize của FXML mới
            stage.centerOnScreen();     // căn giữa cửa sổ trên màn hình
        }
    }

    /**
     * Tô màu badge trạng thái theo từng trạng thái phiên.
     *
     * @param s trạng thái phiên cần áp dụng màu
     */
    private void applyStatusColor(AuctionStatus s) {
        String color = switch (s) {
            case OPEN     -> "#7f8c8d";
            case RUNNING  -> "#27ae60";
            case FINISHED -> "#2d6be4";
            case PAID     -> "#16a085";
            case CANCELED -> "#c0392b";
        };
        lblStatus.setStyle(
                "-fx-background-color: " + color + "; -fx-text-fill: white;"
              + "-fx-padding: 3 10; -fx-background-radius: 12;"
              + "-fx-font-size: 11px; -fx-font-weight: bold;");
    }

    /**
     * Chuyển trạng thái phiên đấu giá sang nhãn tiếng Việt để hiển thị.
     *
     * @param s trạng thái cần chuyển đổi
     * @return chuỗi nhãn tiếng Việt tương ứng
     */
    private String statusLabel(AuctionStatus s) {
        return switch (s) {
            case OPEN     -> "Sắp diễn ra";
            case RUNNING  -> "Đang chạy";
            case FINISHED -> "Đã kết thúc";
            case PAID     -> "Đã thanh toán";
            case CANCELED -> "Đã hủy";
        };
    }

    /**
     * Bản ghi đại diện cho một dòng trong bảng lịch sử đặt giá.
     *
     * @param bidder tên người đặt
     * @param amount số tiền đặt
     * @param time   thời điểm đặt
     * @param type   loại lượt đặt ("Thủ công" hoặc "Auto")
     * @param status trạng thái lượt đặt ("VALID", "OUTBID", ...)
     */
    public record BidRow(
            String bidder,
            double amount,
            LocalDateTime time,
            String type,
            String status
    ) {}
}
