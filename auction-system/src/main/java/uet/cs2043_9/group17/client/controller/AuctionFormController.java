package uet.cs2043_9.group17.client.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import uet.cs2043_9.group17.client.net.ApiClient;
import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.Consumer;

/**
 * Lớp điều khiển form tạo phiên đấu giá mới (dành cho Seller).
 * <p>
 * Cho phép Seller chọn một vật phẩm trong kho cá nhân, đặt giá khởi điểm,
 * giá sàn ẩn (reserve), thời gian bắt đầu/kết thúc, sau đó gọi
 * {@link Seller#createAuction(Item, double, double, LocalDateTime, LocalDateTime)}
 * để tạo đối tượng {@link Auction} với đầy đủ ràng buộc hợp lệ.
 * </p>
 * <p>
 * Tạm thời các phiên đấu giá được lưu vào kho {@link #AUCTION_STORE} (in-memory)
 * cho tới khi {@link DatabaseController} có API CRUD cho bảng {@code auctions}.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class AuctionFormController implements Initializable {

    @FXML private ComboBox<Item> cmbItem;
    @FXML private ImageView imgPreview;
    @FXML private Label lblItemName;
    @FXML private Label lblItemCategory;
    @FXML private Label lblItemCondition;
    @FXML private Label lblItemDescription;

    @FXML private TextField txtStartPrice;
    @FXML private TextField txtReservePrice;

    @FXML private CheckBox chkStartNow;
    @FXML private DatePicker dpStart;
    @FXML private DatePicker dpEnd;
    @FXML private Spinner<Integer> spnStartHour;
    @FXML private Spinner<Integer> spnStartMin;
    @FXML private Spinner<Integer> spnEndHour;
    @FXML private Spinner<Integer> spnEndMin;

    @FXML private Label lblError;
    @FXML private Button btnSave;
    @FXML private Label lblWelcome;

    private User currentUser;
    private Consumer<Auction> onSave;

    /**
     * Kho lưu phiên đấu giá tạm thời (in-memory) cho đến khi có bảng auctions trong DB.
     * Mọi nơi cần đọc danh sách phiên đã tạo (ví dụ {@link MainController}) đều dùng kho này.
     */
    private static final List<Auction> AUCTION_STORE = new ArrayList<>();

    /**
     * Cho phép các controller khác đọc danh sách phiên đấu giá đã tạo.
     *
     * @return danh sách bất biến (đọc-only) các phiên đã tạo
     */
    public static List<Auction> getAuctionStore() {
        return AUCTION_STORE;
    }

    /**
     * Khởi tạo các thành phần tĩnh của form sau khi FXML được nạp.
     * <p>
     * Thiết lập ComboBox chọn vật phẩm, các Spinner giờ/phút và mặc định
     * ngày bắt đầu/kết thúc. Danh sách vật phẩm chỉ được nạp sau khi
     * {@link #setCurrentUser(User)} được gọi.
     * </p>
     *
     * @param url đường dẫn tài nguyên FXML
     * @param rb  gói tài nguyên ngôn ngữ
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        setupItemCombo();
        setupTimeSpinners();
        setupDefaultDates();
    }

    /**
     * Thiết lập người dùng hiện tại (phải là Seller) sau khi điều hướng từ
     * màn hình chính. Nạp danh sách vật phẩm khả dụng vào ComboBox.
     *
     * @param user người dùng hiện tại
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        if (lblWelcome != null && user != null) {
            lblWelcome.setText("Xin chào, " + user.getUsername() + "  [" + user.getRole() + "]");
        }
        loadAvailableItems();
    }

    /**
     * Đăng ký callback được gọi sau khi tạo phiên đấu giá thành công.
     *
     * @param onSave hàm nhận đối tượng {@link Auction} vừa tạo
     */
    public void setOnSave(Consumer<Auction> onSave) {
        this.onSave = onSave;
    }

    /**
     * Cấu hình cách hiển thị Item trong ComboBox (chỉ hiện tên + danh mục).
     */
    private void setupItemCombo() {
        cmbItem.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Item it, boolean empty) {
                super.updateItem(it, empty);
                setText(empty || it == null ? null : it.getName() + "  [" + it.getCategory() + "]");
            }
        });
        cmbItem.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Item it, boolean empty) {
                super.updateItem(it, empty);
                setText(empty || it == null ? null : it.getName() + "  [" + it.getCategory() + "]");
            }
        });
        cmbItem.valueProperty().addListener((obs, oldV, newV) -> updatePreview(newV));
    }

    /**
     * Thiết lập khoảng giá trị và mặc định cho 4 Spinner giờ/phút.
     * <p>
     * Giờ: 0–23, mặc định bắt đầu 9h, kết thúc 21h. Phút: 0–59, bước nhảy 5.
     * </p>
     */
    private void setupTimeSpinners() {
        spnStartHour.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 23, 9));
        spnStartMin .setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 59, 0, 5));
        spnEndHour  .setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 23, 21));
        spnEndMin   .setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 59, 0, 5));
    }

    /**
     * Đặt giá trị mặc định cho 2 DatePicker: bắt đầu hôm nay, kết thúc ngày mai.
     */
    private void setupDefaultDates() {
        LocalDate today = LocalDate.now();
        dpStart.setValue(today);
        dpEnd.setValue(today.plusDays(1));
    }

    /**
     * Nạp danh sách vật phẩm khả dụng (chưa có phiên đấu giá đang chạy).
     * <p>
     * Đọc từ {@link SellerItemsController#getItemStore()} và loại các vật phẩm
     * đã được gắn vào phiên RUNNING hoặc OPEN trong {@link #AUCTION_STORE}.
     * </p>
     */
    private void loadAvailableItems() {
        List<Item> available = new ArrayList<>();
        try {
            for (Dto.ItemDto d : ApiClient.getInstance().listMyItems()) {
                Item it = DatabaseController.toItemEntity(d);
                if (it != null) available.add(it);
            }
        } catch (ApiClient.ApiException e) {
            lblError.setText("Không tải được vật phẩm: " + e.getMessage());
        }
        cmbItem.setItems(FXCollections.observableArrayList(available));
        if (available.isEmpty()) {
            lblError.setText("Bạn chưa có vật phẩm nào khả dụng. Hãy thêm vật phẩm trước khi tạo phiên đấu giá.");
            btnSave.setDisable(true);
        }
    }

    /**
     * Cập nhật vùng xem trước thông tin vật phẩm khi người dùng đổi lựa chọn.
     */
    private void updatePreview(Item it) {
        if (it == null) {
            lblItemName.setText("(chưa chọn vật phẩm)");
            lblItemCategory.setText("—");
            lblItemCondition.setText("—");
            lblItemDescription.setText("");
            imgPreview.setImage(null);
            return;
        }
        lblItemName.setText(it.getName());
        lblItemCategory.setText(it.getCategory());
        lblItemCondition.setText(it.getCondition());
        lblItemDescription.setText(it.getDescription() == null ? "" : it.getDescription());
        loadPreviewImage(it.getImageUrl());
    }

    /**
     * Nạp ảnh xem trước cho vật phẩm vừa chọn vào {@link #imgPreview}.
     * <p>
     * URL rỗng hoặc lỗi tải đều đặt preview về {@code null} — không hiển thị
     * placeholder vì khu vực preview của form này không có Label thay thế.
     * </p>
     *
     * @param url URL hoặc {@code file://} URI của ảnh; có thể {@code null}
     */
    private void loadPreviewImage(String url) {
        if (url == null || url.isBlank()) {
            imgPreview.setImage(null);
            return;
        }
        try {
            imgPreview.setImage(new Image(url, true));
        } catch (Exception ex) {
            imgPreview.setImage(null);
        }
    }

    /**
     * Bật/tắt phần nhập thời gian bắt đầu khi tick "Bắt đầu ngay".
     */
    @FXML
    private void handleToggleStartNow() {
        boolean now = chkStartNow.isSelected();
        dpStart.setDisable(now);
        spnStartHour.setDisable(now);
        spnStartMin.setDisable(now);
    }

    /**
     * Xử lý sự kiện tạo phiên đấu giá khi bấm "Tạo phiên".
     * <p>
     * Validate đầu vào → ép kiểu {@code currentUser} sang {@link Seller}
     * → gọi {@link Seller#createAuction} → gán Item/Seller cho Auction
     * → lưu vào {@link #AUCTION_STORE} → gọi callback {@link #onSave}.
     * </p>
     */
    @FXML
    private void handleSave() {
        lblError.setText("");

        if (!(currentUser instanceof Seller seller)) {
            lblError.setText("Tài khoản hiện tại không phải Seller.");
            return;
        }

        Item item = cmbItem.getValue();
        if (item == null) {
            lblError.setText("Vui lòng chọn vật phẩm.");
            return;
        }

        Double startPrice = parsePositiveDouble(txtStartPrice.getText(), "Giá khởi điểm");
        if (startPrice == null) return;

        Double reservePrice = parsePositiveDouble(txtReservePrice.getText(), "Giá sàn");
        if (reservePrice == null) return;

        if (reservePrice < startPrice) {
            lblError.setText("Giá sàn phải lớn hơn hoặc bằng giá khởi điểm.");
            return;
        }

        LocalDateTime startTime = chkStartNow.isSelected()
                ? LocalDateTime.now().plusSeconds(2)     // +2s để chắc chắn scheduler bắt được
                : combineDateTime(dpStart.getValue(), spnStartHour.getValue(), spnStartMin.getValue());

        LocalDateTime endTime =
                combineDateTime(dpEnd.getValue(), spnEndHour.getValue(), spnEndMin.getValue());

        if (startTime == null || endTime == null) {
            lblError.setText("Vui lòng chọn đầy đủ ngày bắt đầu và kết thúc.");
            return;
        }
        if (!endTime.isAfter(startTime)) {
            lblError.setText("Thời gian kết thúc phải sau thời gian bắt đầu.");
            return;
        }
        if (endTime.isBefore(LocalDateTime.now())) {
            lblError.setText("Thời gian kết thúc phải ở tương lai.");
            return;
        }

        // Gọi REST tạo phiên trên server (DB là source of truth, không còn AUCTION_STORE)
        Dto.CreateAuctionRequest req = new Dto.CreateAuctionRequest(
                item.getId(), startPrice, reservePrice, startTime, endTime);
        try {
            Dto.AuctionDetailDto created = ApiClient.getInstance().createAuction(req);
            // Tạm dựng Auction entity tối thiểu để callback (giữ tương thích)
            Auction auction = DatabaseController.toAuctionEntity(created);
            AUCTION_STORE.add(auction);
            if (onSave != null) onSave.accept(auction);
            backToMain();
        } catch (ApiClient.ApiException e) {
            lblError.setText("Server từ chối tạo phiên: " + e.getMessage());
        }
    }

    /**
     * Parse chuỗi thành {@code double} không âm; nếu lỗi, hiển thị thông báo
     * tại {@link #lblError} và trả về {@code null} để caller dừng xử lý.
     * <p>
     * Cho phép dấu phẩy phân tách hàng nghìn (vd "1,000,000") bằng cách loại
     * bỏ trước khi parse. Yêu cầu giá trị ≥ 0.
     * </p>
     *
     * @param raw        chuỗi đầu vào từ ô nhập (có thể {@code null}/trống)
     * @param fieldLabel tên trường để chèn vào thông báo lỗi
     * @return giá trị {@code Double} hợp lệ, hoặc {@code null} nếu đầu vào không hợp lệ
     */
    private Double parsePositiveDouble(String raw, String fieldLabel) {
        if (raw == null || raw.trim().isEmpty()) {
            lblError.setText(fieldLabel + " không được để trống.");
            return null;
        }
        try {
            double v = Double.parseDouble(raw.trim().replace(",", ""));
            if (v < 0) {
                lblError.setText(fieldLabel + " phải lớn hơn hoặc bằng 0.");
                return null;
            }
            return v;
        } catch (NumberFormatException ex) {
            lblError.setText(fieldLabel + " phải là số hợp lệ.");
            return null;
        }
    }

    /**
     * Gộp {@link LocalDate} cùng giờ/phút thành {@link LocalDateTime}.
     *
     * @param date   ngày, có thể {@code null}
     * @param hour   giờ trong ngày (0–23), có thể {@code null}
     * @param minute phút trong giờ (0–59), có thể {@code null}
     * @return đối tượng {@link LocalDateTime} ghép từ 3 thành phần, hoặc {@code null}
     *         nếu bất kỳ thành phần nào bị {@code null}
     */
    private LocalDateTime combineDateTime(LocalDate date, Integer hour, Integer minute) {
        if (date == null || hour == null || minute == null) return null;
        return LocalDateTime.of(date, java.time.LocalTime.of(hour, minute));
    }

    /**
     * Huỷ thao tác và quay về màn hình chính (không tạo phiên đấu giá).
     */
    @FXML
    private void handleCancel() {
        backToMain();
    }

    /**
     * Quay về màn hình chính, giữ nguyên trạng thái cửa sổ (full-screen / maximized).
     */
    private void backToMain() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
            Parent root = loader.load();

            MainController main = loader.getController();
            main.setCurrentUser(currentUser);

            Stage stage = (Stage) btnSave.getScene().getWindow();
            stage.setTitle("Auction System");

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblError.setText("Không quay lại được màn hình chính: " + e.getMessage());
        }
    }
}
