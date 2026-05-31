package uet.cs2043_9.group17.client.controller;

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
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import javafx.util.Duration;
import uet.cs2043_9.group17.client.net.ApiClient;
import uet.cs2043_9.group17.client.net.SocketEventListener;
import uet.cs2043_9.group17.client.net.SocketSubscriber;
import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.observer.Observer;
import uet.cs2043_9.group17.server.util.Dto;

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
public class AuctionDetailController implements Initializable, Observer, SocketEventListener {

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
    @FXML private Button btnPay;

    // ===== WELCOME (header bên phải) =====
    @FXML private Label lblWelcome;

    // ===== STATE =====
    private User currentUser;
    private Auction auction;                 // tham chiếu đến phiên thực tế (Subject) khi đã wire vào DB
    private String auctionId;
    private String currentLeaderId;          // id người dẫn đầu hiện tại — sau khi phiên FINISHED chính là winner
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
        if (lblWelcome != null && user != null) {
            lblWelcome.setText("Xin chào, " + user.getUsername() + "  [" + user.getRole() + "]");
        }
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
        currentLeaderId = leader != null ? leader.getId() : null;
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
        updatePayButton();
        lblFooterStatus.setText("Cập nhật real-time từ phiên " + a.getAuctionId());
    }

    /**
     * Quy tắc hiển thị nút "Thanh toán":
     * <ul>
     *   <li>Phiên chưa FINISHED (đang chạy / đã hủy / đã PAID) → ẨN nút.</li>
     *   <li>Phiên FINISHED có winner → HIỆN nút cho mọi viewer:
     *     <ul>
     *       <li>Viewer là winner → enabled (click được, mở màn hình thanh toán)</li>
     *       <li>Viewer không phải winner → DISABLED + tooltip giải thích</li>
     *     </ul>
     *   </li>
     *   <li>Phiên FINISHED không có winner (edge case) → ẨN nút.</li>
     * </ul>
     */
    private void updatePayButton() {
        if (btnPay == null) return;

        boolean isFinished = status == AuctionStatus.FINISHED;
        boolean hasWinner  = currentLeaderId != null;
        boolean show       = isFinished && hasWinner;

        btnPay.setVisible(show);
        btnPay.setManaged(show);

        if (!show) return;

        boolean iAmWinner = currentUser != null
                && currentLeaderId.equals(currentUser.getId());
        btnPay.setDisable(!iAmWinner);
        btnPay.setTooltip(iAmWinner
                ? new Tooltip("Bấm để thanh toán qua VNPay")
                : new Tooltip("Chỉ người chiến thắng được thanh toán phiên này"));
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
        Dto.AuctionDetailDto dto;
        try {
            dto = ApiClient.getInstance().getAuction(auctionId);//Dùng rest để lấy trạng thái ban đầu
        } catch (ApiClient.ApiException e) {
            lblFooterStatus.setText("Không tải được phiên: " + e.getMessage());
            return;
        }
        if (dto == null) {
            lblFooterStatus.setText("Phiên không tồn tại");
            return;
        }

        this.startPrice   = dto.startPrice();
        this.currentPrice = dto.currentPrice();
        this.status       = dto.status() != null ? dto.status() : AuctionStatus.OPEN;
        this.endTime      = dto.endTime() != null ? dto.endTime() : LocalDateTime.now();

        lblAuctionId.setText(dto.auctionId());

        // Item
        Dto.ItemDto it = dto.item();
        if (it != null) {
            lblItemName    .setText(it.name() != null ? it.name() : "(?)");
            lblCategory    .setText(it.category() != null ? it.category() : "");
            lblCondition   .setText(it.condition() != null ? it.condition() : "");
            lblDescription .setText(it.description() != null ? it.description() : "");
            loadItemImage(it.imageUrl());
        } else {
            lblItemName.setText("(chưa gán vật phẩm)");
            loadItemImage(null);
        }

        // Seller + leader
        lblSellerName.setText(dto.seller() != null ? dto.seller().username() : "—");
        currentLeaderId = dto.currentLeader() != null ? dto.currentLeader().id() : null;

        // Trạng thái + giá + thời gian
        lblStatus      .setText(statusLabel(status));
        applyStatusColor(status);
        lblEndTime     .setText("Kết thúc lúc: " + endTime.format(FMT));
        lblStartPrice  .setText(String.format("%,.0f VNĐ", startPrice));
        lblCurrentPrice.setText(String.format("%,.0f VNĐ", currentPrice));
        lblCurrentLeader.setText(dto.currentLeader() != null
                ? dto.currentLeader().username() : "Chưa có");
        lblMinNextBid  .setText(String.format(
                "Giá tối thiểu cho lượt kế tiếp: %,.0f VNĐ", currentPrice + bidStep));
        txtBidAmount   .setPromptText(String.format("≥ %,.0f", currentPrice + bidStep));
        lblBidError    .setText("");

        // Lịch sử bid
        bidRows.clear();
        bidSeries.getData().clear();
        if (dto.bids() != null) {
            // Bids server trả theo thứ tự tăng dần thời gian → bảng hiển thị mới-trước,
            // chart vẽ từ cũ → mới
            for (Dto.BidDto b : dto.bids()) {
                addBidPointToChart(b.amount());
            }
            for (int i = dto.bids().size() - 1; i >= 0; i--) {
                Dto.BidDto b = dto.bids().get(i);
                bidRows.add(new BidRow(
                        b.bidderUsername() != null ? b.bidderUsername() : "(?)",
                        b.amount(),
                        b.timestamp() != null ? b.timestamp() : LocalDateTime.now(),
                        b.autoBid() ? "Auto" : "Thủ công",
                        b.status() != null ? b.status() : "VALID"
                ));
            }
        }

        // Subscribe socket để nhận realtime cho phiên này
        SocketSubscriber sub = SocketSubscriber.getInstance();
        sub.addListener(this);
        if (!sub.isConnected() && currentUser != null && ApiClient.getInstance().authToken() != null) {
            sub.connect(currentUser.getId(), ApiClient.getInstance().authToken());
        }
        sub.subscribe(auctionId);

        countdownTimer.playFromStart();
        updatePayButton();
        lblFooterStatus.setText("Đã tải phiên " + auctionId + " từ server (realtime đang bật)");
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

        // Gọi REST đặt giá. Cập nhật UI sẽ đến qua Socket (BID_UPDATE).
        try {
            ApiClient.getInstance().placeBid(auctionId, amt, false);
            txtBidAmount.clear();
            lblFooterStatus.setText(String.format("Đã gửi bid %,.0f VNĐ, chờ xác nhận realtime…", amt));
        } catch (ApiClient.ApiException e) {
            lblBidError.setText("Lỗi: " + e.getMessage()); //Api trả về error code
        }
    }

    /**
     * Bật/tắt khu vực nhập giá tối đa của Auto-bid theo trạng thái checkbox.
     * Khi tắt, đồng thời gọi {@code DELETE /auctions/{id}/autobid} để hủy
     * cấu hình hiện hành trên server.
     */
    @FXML
    private void handleToggleAutoBid() {
        boolean on = chkAutoBid.isSelected();
        txtMaxBid    .setDisable(!on);
        btnSaveAutoBid.setDisable(!on);
        if (!on) {
            txtMaxBid.clear();
            if (auctionId != null && currentUser != null
                    && "BIDDER".equalsIgnoreCase(currentUser.getRole())
                    && ApiClient.getInstance().isAuthenticated()) {
                ApiClient.getInstance().cancelAutoBid(auctionId);
            }
            lblFooterStatus.setText("Đã tắt Auto-bid.");
        }
    }

    /**
     * Lưu cấu hình Auto-bid (giá tối đa + bước nhảy) cho người dùng hiện tại,
     * gọi REST {@code POST /auctions/{id}/autobid}.
     */
    @FXML
    private void handleSaveAutoBid() {
        String raw = txtMaxBid.getText().trim().replace(",", "").replace(".", "");
        if (raw.isEmpty()) {
            lblFooterStatus.setText("Chưa nhập giá tối đa cho Auto-bid.");
            return;
        }
        if (currentUser == null || !"BIDDER".equalsIgnoreCase(currentUser.getRole())) {
            lblFooterStatus.setText("Chỉ Bidder mới dùng được Auto-bid.");
            return;
        }
        try {
            double max = Double.parseDouble(raw);
            if (max <= currentPrice) {
                lblFooterStatus.setText("Giá tối đa phải lớn hơn giá hiện tại.");
                return;
            }
            // Increment mặc định = bidStep (100k VNĐ). Sau này có thể cho user nhập riêng.
            ApiClient.getInstance().saveAutoBid(auctionId, max, bidStep);
            lblFooterStatus.setText(String.format(
                    "Đã bật Auto-bid với giá tối đa %,.0f VNĐ (bước %,.0f)", max, bidStep));
        } catch (NumberFormatException ex) {
            lblFooterStatus.setText("Giá tối đa không hợp lệ.");
        } catch (ApiClient.ApiException ex) {
            lblFooterStatus.setText("Không lưu được Auto-bid: " + ex.getMessage());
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
        try {
            ApiClient.getInstance().closeAuction(auctionId);
            // Status thực sự sẽ đến qua Socket AUCTION_CLOSED — UI cập nhật ở onAuctionClosed.
            lblFooterStatus.setText("Đã yêu cầu đóng phiên, chờ xác nhận từ server…");
        } catch (ApiClient.ApiException e) {
            lblFooterStatus.setText("Không đóng được phiên: " + e.getMessage());
        }
    }

    /**
     * Mở màn hình thanh toán cho người thắng phiên.
     * <p>
     * Truyền {@link Auction} thực (nếu có) sang {@link PaymentController}.
     * Nếu đang chạy mock data và chưa có Auction thật, tạo một Auction
     * tạm để PaymentController vẫn hiển thị được thông tin từ UI hiện tại.
     * </p>
     */
    @FXML
    private void handlePay() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/payment.fxml"));
            Parent root = loader.load();

            PaymentController payCtrl = loader.getController();
            payCtrl.setCurrentUser(currentUser);
            // Fetch lại Auction tươi nhất từ server để Payment có đủ thông tin
            Auction freshAuction = DatabaseController.getInstance().loadAuctionEntity(auctionId);
            payCtrl.setAuction(freshAuction);

            if (countdownTimer != null) countdownTimer.stop();
            // Unsubscribe socket — không cần realtime ở màn hình payment
            SocketSubscriber.getInstance().unsubscribe(auctionId);
            SocketSubscriber.getInstance().removeListener(this);

            Stage stage = (Stage) lblAuctionId.getScene().getWindow();
            stage.setTitle("Auction System - Thanh toán");
            stage.setResizable(true);

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblFooterStatus.setText("Không mở được màn hình thanh toán: " + e.getMessage());
        }
    }

    /**
     * Quay lại màn hình chính, đảm bảo dừng timer trước khi chuyển scene.
     *
     * @throws IOException nếu không thể tải file FXML màn hình chính
     */
    @FXML
    private void handleBack() throws IOException {
        if (countdownTimer != null) countdownTimer.stop();
        // Unsubscribe socket trước khi rời màn hình để không nhận update thừa
        if (auctionId != null) {
            SocketSubscriber.getInstance().unsubscribe(auctionId);
        }
        SocketSubscriber.getInstance().removeListener(this);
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
     * Nạp ảnh vật phẩm vào {@link #imgItem} từ URL (http(s)://...) hoặc file:// URI
     * mà seller đã upload qua FileChooser. Trả {@code null} hoặc lỗi đều ẩn ảnh.
     *
     * @param url URL hoặc {@code file://} URI của ảnh; có thể {@code null}
     */
    private void loadItemImage(String url) {
        if (imgItem == null) return;
        if (url == null || url.isBlank()) {
            imgItem.setImage(null);
            return;
        }
        try {
            imgItem.setImage(new Image(url, 580, 460, true, true, true));
        } catch (Exception ex) {
            imgItem.setImage(null);
        }
    }

    /**
     * Tô màu badge trạng thái theo từng trạng thái phiên.
     * <p>
     * Bảng màu: xám (OPEN), xanh lá (RUNNING), xanh dương (FINISHED),
     * xanh teal (PAID), đỏ (CANCELED). Áp CSS inline trực tiếp lên
     * {@link #lblStatus}.
     * </p>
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

    // ===== SocketEventListener — nhận realtime từ server =====

    /**
     * Xử lý sự kiện realtime khi server thông báo có lượt đặt giá mới.
     * <p>
     * Bỏ qua event không thuộc phiên đang xem. Mọi cập nhật UI phải chạy trên
     * JavaFX Application Thread nên được wrap trong {@link Platform#runLater}.
     * Cập nhật: giá hiện tại, người dẫn đầu, giá tối thiểu lượt kế, biểu đồ
     * và thêm dòng mới (đầu danh sách) vào bảng lịch sử bid.
     * </p>
     *
     * @param aId            mã phiên đấu giá phát sinh sự kiện
     * @param price          giá mới nhất sau khi đặt
     * @param leaderUserId   id của người dẫn đầu mới ("NONE" nếu chưa có)
     * @param leaderUsername username người dẫn đầu mới
     * @param bidCount       tổng số lượt đặt giá đến thời điểm hiện tại
     * @param bidTime        thời điểm đặt giá
     * @param autoBid        {@code true} nếu là lượt do Auto-bid sinh ra
     */
    @Override
    public void onBidUpdate(String aId, double price, String leaderUserId,
                            String leaderUsername, int bidCount, LocalDateTime bidTime,
                            boolean autoBid) {
        if (!aId.equals(auctionId)) return;//check xem có đúng auction hay không
        Platform.runLater(() -> {
            currentPrice = price;
            currentLeaderId = (leaderUserId != null && !"NONE".equals(leaderUserId))
                    ? leaderUserId : null;
            lblCurrentPrice.setText(String.format("%,.0f VNĐ", price));
            lblCurrentLeader.setText(leaderUsername != null && !"NONE".equals(leaderUsername)
                    ? leaderUsername : "Chưa có");
            lblMinNextBid.setText(String.format(
                    "Giá tối thiểu cho lượt kế tiếp: %,.0f VNĐ", price + bidStep));
            // Cập nhật cả placeholder của ô nhập bid để khớp với giá tối thiểu mới
            txtBidAmount.setPromptText(String.format("≥ %,.0f", price + bidStep));
            addBidPointToChart(price);
            bidRows.add(0, new BidRow(
                    leaderUsername != null ? leaderUsername : "(?)",
                    price, bidTime, autoBid ? "Auto" : "Thủ công", "VALID"));
            lblFooterStatus.setText(String.format(
                    "Cập nhật realtime: bid mới %,.0f VNĐ%s",
                    price, autoBid ? " (Auto-bid)" : ""));
        });
    }

    /**
     * Xử lý sự kiện anti-sniping: server tự gia hạn thời gian kết thúc của phiên
     * khi có bid sát giờ chốt.
     * <p>
     * Cập nhật {@link #endTime} và label "Kết thúc lúc" để đồng hồ đếm ngược
     * tự nhảy theo giờ mới ở chu kỳ tick kế tiếp.
     * </p>
     *
     * @param aId    mã phiên đấu giá phát sinh sự kiện
     * @param newEnd thời điểm kết thúc mới sau khi gia hạn
     */
    @Override
    public void onTimeExtended(String aId, LocalDateTime newEnd) {
        if (!aId.equals(auctionId)) return;
        Platform.runLater(() -> {
            endTime = newEnd;
            lblEndTime.setText("Kết thúc lúc: " + endTime.format(FMT));
            lblFooterStatus.setText("Anti-sniping: đã gia hạn phiên");
        });
    }

    /**
     * Xử lý sự kiện phiên đấu giá đóng (do hết giờ, Seller chốt sớm, hoặc Admin huỷ).
     * <p>
     * Dừng timer đếm ngược, cập nhật trạng thái cuối, vô hiệu hoá các ô đặt giá,
     * cập nhật nút Thanh toán (nếu người xem là winner) và bật Alert thông báo
     * kết quả cho người dùng.
     * </p>
     *
     * @param aId            mã phiên đấu giá phát sinh sự kiện
     * @param finalStatus    trạng thái cuối ({@code FINISHED} hoặc {@code CANCELED})
     * @param winnerUserId   id người thắng phiên ("NONE" nếu không có)
     * @param winnerUsername username người thắng phiên
     * @param finalPrice     giá chốt cuối cùng
     */
    @Override
    public void onAuctionClosed(String aId, String finalStatus,
                                String winnerUserId, String winnerUsername,
                                double finalPrice) {
        if (!aId.equals(auctionId)) return;
        Platform.runLater(() -> {
            if (countdownTimer != null) countdownTimer.stop();
            try { status = AuctionStatus.valueOf(finalStatus); }
            catch (Exception e) { status = AuctionStatus.FINISHED; }
            currentPrice = finalPrice;
            // Winner do server gửi qua AUCTION_CLOSED có authoritative — set lại để chắc chắn
            currentLeaderId = (winnerUserId != null && !"NONE".equals(winnerUserId))
                    ? winnerUserId : null;
            lblStatus.setText(statusLabel(status));
            applyStatusColor(status);
            lblCountdown.setText("ĐÃ KẾT THÚC");
            lblCountdown.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #999;");
            btnPlaceBid.setDisable(true);
            chkAutoBid.setDisable(true);
            txtBidAmount.setDisable(true);
            updatePayButton();
            lblFooterStatus.setText("Phiên đã đóng: " + finalStatus);

            showAuctionClosedAlert(finalStatus, winnerUserId, winnerUsername, finalPrice);
        });
    }

    /**
     * Hiển thị Alert thông báo kết thúc phiên. Nội dung tuỳ thuộc người xem
     * có phải winner hay không:
     * <ul>
     *   <li>Phiên CANCELED → "Phiên đã hủy"</li>
     *   <li>Không có winner → "Phiên kết thúc, không có người thắng"</li>
     *   <li>currentUser là winner → "Chúc mừng, bạn đã chiến thắng"</li>
     *   <li>Ngược lại → "[winnerUsername] đã chiến thắng"</li>
     * </ul>
     */
    private void showAuctionClosedAlert(String finalStatus, String winnerUserId,
                                        String winnerUsername, double finalPrice) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Kết thúc phiên đấu giá");
        alert.setHeaderText("Phiên " + auctionId);

        boolean hasWinner = winnerUserId != null && !"NONE".equals(winnerUserId);
        boolean iAmWinner = hasWinner && currentUser != null
                && winnerUserId.equals(currentUser.getId());

        String content;
        if ("CANCELED".equalsIgnoreCase(finalStatus)) {
            content = "Phiên đã hủy (không đạt giá sàn ẩn hoặc bị Admin huỷ).";
        } else if (!hasWinner) {
            content = "Phiên kết thúc nhưng không có người chiến thắng.";
        } else if (iAmWinner) {
            content = String.format("Chúc mừng, bạn đã chiến thắng!%nGiá thắng: %,.0f VNĐ",
                    finalPrice);
        } else {
            content = String.format("%s đã chiến thắng.%nGiá thắng: %,.0f VNĐ",
                    winnerUsername, finalPrice);
        }
        alert.setContentText(content);
        alert.show();   // non-blocking để không freeze realtime updates
    }

    /**
     * Nhận thông báo riêng dành cho người vừa bị vượt giá.
     * <p>
     * Server gửi sự kiện này tới đúng bidder vừa mất vị trí dẫn đầu;
     * controller hiển thị thông báo ở footer để người dùng biết và quyết
     * định có đặt giá tiếp hay không.
     * </p>
     *
     * @param aId      mã phiên đấu giá phát sinh sự kiện
     * @param newPrice giá mới vừa vượt qua bidder
     */
    @Override
    public void onOutbid(String aId, double newPrice) {
        if (!aId.equals(auctionId)) return;
        Platform.runLater(() -> lblFooterStatus.setText(
                String.format("Bạn vừa bị vượt giá. Giá mới: %,.0f VNĐ", newPrice)));
    }

    /**
     * Cập nhật chỉ báo trạng thái kết nối realtime ở footer.
     *
     * @param connected {@code true} nếu kết nối socket đang hoạt động,
     *                  {@code false} nếu đang mất kết nối/thử kết nối lại
     */
    @Override
    public void onConnectionChanged(boolean connected) {
        Platform.runLater(() -> lblFooterStatus.setText(
                connected ? "Kết nối realtime đã sẵn sàng" : "Mất kết nối realtime — đang thử lại…"));
    }
}
