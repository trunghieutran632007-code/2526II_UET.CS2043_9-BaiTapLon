package uet.cs2043_9.group17.client.controller;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import uet.cs2043_9.group17.client.net.ApiClient;
import uet.cs2043_9.group17.model.entity.Art;
import uet.cs2043_9.group17.model.entity.Electronics;
import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.model.entity.Vehicle;
import uet.cs2043_9.group17.server.util.Dto;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.UUID;

/**
 * Lớp điều khiển giao diện quản lý vật phẩm của Seller.
 * <p>
 * Cho phép Seller xem danh sách vật phẩm của mình, thêm vật phẩm mới,
 * sửa hoặc xoá vật phẩm hiện có. Khi xoá, kiểm tra trạng thái phiên đấu giá
 * để không cho phép xoá vật phẩm đang được đấu giá.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class SellerItemsController implements Initializable {

    @FXML private Label lblWelcome;
    @FXML private Label lblStatus;
    @FXML private TextField txtSearch;
    @FXML private ComboBox<String> cmbCategory;
    @FXML private Button btnAdd;

    @FXML private TableView<ItemRow> tableItems;
    @FXML private TableColumn<ItemRow, String> colId;
    @FXML private TableColumn<ItemRow, String> colName;
    @FXML private TableColumn<ItemRow, String> colCategory;
    @FXML private TableColumn<ItemRow, String> colCondition;
    @FXML private TableColumn<ItemRow, String> colStatus;
    @FXML private TableColumn<ItemRow, String> colAction;

    private User currentUser;
    private final ObservableList<ItemRow> allRows = FXCollections.observableArrayList();

    /**
     * Kho lưu vật phẩm tạm thời (in-memory) cho đến khi có bảng items trong DB.
     * Khi {@link DatabaseController} có các API CRUD cho item, chuyển sang DB.
     */
    private static final List<Item> ITEM_STORE = new ArrayList<>();

    /**
     * Cho phép các controller khác (ví dụ {@link AuctionFormController}) đọc
     * danh sách vật phẩm hiện có để chọn khi tạo phiên đấu giá.
     *
     * @return danh sách vật phẩm trong kho (tham chiếu trực tiếp, không clone)
     */
    public static List<Item> getItemStore() {
        return ITEM_STORE;
    }

    /**
     * Khởi tạo các thành phần tĩnh của giao diện ngay sau khi FXML được nạp.
     * <p>
     * Chỉ thiết lập cấu trúc bảng và bộ lọc danh mục — dữ liệu thực tế
     * sẽ được nạp sau khi {@link #setCurrentUser(User)} được gọi
     * (vì cần biết Seller hiện tại là ai).
     * </p>
     *
     * @param url đường dẫn tài nguyên FXML
     * @param rb  gói tài nguyên ngôn ngữ
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        setupTable();
        setupCategoryFilter();
    }

    /**
     * Thiết lập người dùng hiện tại sau khi điều hướng từ màn hình chính.
     *
     * @param user đối tượng {@link User} đã đăng nhập (vai trò SELLER)
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        lblWelcome.setText("Xin chào, " + user.getUsername() + "  [" + user.getRole() + "]");
        loadItems();
    }

    /**
     * Cấu hình các cột của bảng vật phẩm và gắn 2 nút Sửa/Xoá vào cột thao tác.
     * <p>
     * Mỗi cột được gắn {@code cellValueFactory} để rút dữ liệu từ {@link ItemRow},
     * cột thao tác dùng {@link TableCell} tuỳ biến đặt {@link HBox} chứa nút
     * "Sửa" và "Xoá" với màu sắc + handler tương ứng.
     * </p>
     */
    private void setupTable() {
        colId       .setCellValueFactory(d -> new SimpleStringProperty(shortId(d.getValue().id())));
        colName     .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().name()));
        colCategory .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().category()));
        colCondition.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().condition()));
        colStatus   .setCellValueFactory(d -> new SimpleStringProperty(d.getValue().auctionStatus()));

        colAction.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit = new Button("Sửa");
            private final Button btnDelete = new Button("Xoá");
            private final HBox box = new HBox(6, btnEdit, btnDelete);
            {
                btnEdit.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white;" +
                        "-fx-cursor: hand; -fx-font-size: 11px; -fx-background-radius: 3;");
                btnDelete.setStyle("-fx-background-color: #c0392b; -fx-text-fill: white;" +
                        "-fx-cursor: hand; -fx-font-size: 11px; -fx-background-radius: 3;");
                btnEdit.setOnAction(e -> handleEdit(getTableView().getItems().get(getIndex())));
                btnDelete.setOnAction(e -> handleDelete(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                setGraphic(empty ? null : box);
            }
        });

        tableItems.setItems(allRows);
    }

    /**
     * Thiết lập các lựa chọn cho ComboBox lọc theo danh mục vật phẩm.
     * <p>
     * Bao gồm "Tất cả" (mặc định) cùng 3 danh mục ART / ELECTRONICS / VEHICLE
     * khớp với các giá trị enum bên server.
     * </p>
     */
    private void setupCategoryFilter() {
        cmbCategory.setItems(FXCollections.observableArrayList(
                "Tất cả", "ART", "ELECTRONICS", "VEHICLE"
        ));
        cmbCategory.setValue("Tất cả");
    }

    /**
     * Nạp danh sách vật phẩm của Seller hiện tại từ kho lưu trữ vào bảng.
     */
    private void loadItems() {
        ITEM_STORE.clear();
        try {
            List<Dto.ItemDto> dtos = ApiClient.getInstance().listMyItems();
            for (Dto.ItemDto d : dtos) {
                Item it = DatabaseController.toItemEntity(d);
                if (it != null) ITEM_STORE.add(it);
            }
        } catch (ApiClient.ApiException e) {
            lblStatus.setText("Không tải được danh sách: " + e.getMessage());
            return;
        }
        allRows.setAll(ITEM_STORE.stream().map(this::toRow).toList());
        lblStatus.setText("Đã tải " + allRows.size() + " vật phẩm từ server");
    }

    /**
     * Chuyển đổi {@link Item} thành dòng hiển thị {@link ItemRow}.
     */
    private ItemRow toRow(Item item) {
        // TODO: tra cứu phiên đấu giá thực tế khi có Auction store/DB
        String status = "Chưa đấu giá";
        return new ItemRow(item.getId(), item.getName(), item.getCategory(),
                item.getCondition(), status);
    }

    /**
     * Rút gọn UUID hiển thị (8 ký tự đầu) cho dễ đọc trên bảng.
     */
    private String shortId(String id) {
        return id == null ? "" : (id.length() > 8 ? id.substring(0, 8) : id);
    }

    /**
     * Lọc bảng vật phẩm theo từ khoá tên và danh mục đã chọn.
     * <p>
     * Lọc chạy client-side trên {@link #allRows} đã cache (không gọi lại API).
     * Khớp tên không phân biệt hoa/thường; danh mục so khớp chính xác trừ khi
     * chọn "Tất cả".
     * </p>
     */
    @FXML
    private void handleSearch() {
        String keyword = txtSearch.getText().trim().toLowerCase();
        String cat = cmbCategory.getValue();

        ObservableList<ItemRow> result = allRows.filtered(r -> {
            boolean matchName = keyword.isEmpty() || r.name().toLowerCase().contains(keyword);
            boolean matchCat  = "Tất cả".equals(cat) || r.category().equals(cat);
            return matchName && matchCat;
        });

        tableItems.setItems(result);
        lblStatus.setText("Tìm thấy " + result.size() + " vật phẩm");
    }

    /**
     * Đặt lại bộ lọc về trạng thái mặc định và hiển thị lại toàn bộ vật phẩm.
     * <p>
     * Không gọi lại API — chỉ trả về bảng đã cache trong {@link #allRows}.
     * Nếu cần dữ liệu mới nhất từ server, người dùng cần thoát/quay lại
     * màn hình hoặc dùng nút làm mới khác.
     * </p>
     */
    @FXML
    private void handleReset() {
        txtSearch.clear();
        cmbCategory.setValue("Tất cả");
        tableItems.setItems(allRows);
        lblStatus.setText("Đã tải " + allRows.size() + " vật phẩm");
    }

    /**
     * Mở form thêm vật phẩm mới (không truyền item nào để form ở chế độ "Thêm").
     */
    @FXML
    private void handleAdd() {
        openForm(null);
    }

    /**
     * Mở form sửa cho một vật phẩm đã chọn từ bảng.
     * <p>
     * Tra cứu {@link Item} đầy đủ trong kho theo {@code id} của hàng;
     * nếu không tìm thấy (vd dữ liệu bị lệch), hiển thị thông báo lỗi.
     * </p>
     *
     * @param row hàng vật phẩm mà người dùng vừa bấm nút "Sửa"
     */
    private void handleEdit(ItemRow row) {
        Item item = findItemById(row.id());
        if (item == null) {
            lblStatus.setText("Không tìm thấy vật phẩm để sửa.");
            return;
        }
        openForm(item);
    }

    /**
     * Xoá một vật phẩm sau khi người dùng xác nhận trên hộp thoại.
     * <p>
     * Gọi {@link ApiClient#deleteItem(String)}; nếu server từ chối (vd vật phẩm
     * đang gắn vào phiên đấu giá đang chạy), hiển thị thông báo ở footer
     * thay vì xoá khỏi bảng client.
     * </p>
     *
     * @param row hàng vật phẩm mà người dùng yêu cầu xoá
     */
    private void handleDelete(ItemRow row) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận xoá");
        confirm.setHeaderText("Bạn có chắc muốn xoá vật phẩm này?");
        confirm.setContentText(row.name() + " (" + shortId(row.id()) + ")\n"
                + "Hành động này không thể hoàn tác.");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            boolean ok = ApiClient.getInstance().deleteItem(row.id());
            if (ok) {
                loadItems();
                lblStatus.setText("Đã xoá vật phẩm: " + row.name());
            } else {
                lblStatus.setText("Server từ chối xoá: " + row.name());
            }
        }
    }

    /**
     * Tải {@code item-form.fxml} và chuyển scene tới form Thêm/Sửa vật phẩm.
     * <p>
     * Truyền {@link User} hiện tại sang form, gán {@code itemToEdit} để form
     * tự nhận biết đang ở chế độ Thêm ({@code null}) hay Sửa, và đăng ký
     * callback {@link #onItemSaved(Item, boolean)} để xử lý kết quả lưu.
     * Giữ nguyên trạng thái cửa sổ nếu đang fullscreen/maximize.
     * </p>
     *
     * @param itemToEdit vật phẩm cần sửa, hoặc {@code null} để thêm mới
     */
    private void openForm(Item itemToEdit) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/item-form.fxml"));
            Parent root = loader.load();

            ItemFormController formCtrl = loader.getController();
            formCtrl.setCurrentUser(currentUser);
            formCtrl.setItemToEdit(itemToEdit);
            formCtrl.setOnSave(this::onItemSaved);

            Stage stage = (Stage) tableItems.getScene().getWindow();
            stage.setTitle(itemToEdit == null ? "Thêm vật phẩm" : "Sửa vật phẩm");

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblStatus.setText("Không mở được form: " + e.getMessage());
        }
    }

    /**
     * Callback được {@link ItemFormController} gọi sau khi lưu thành công.
     */
    private void onItemSaved(Item saved, boolean isNew) {
        Dto.CreateItemRequest req = buildCreateRequest(saved);
        try {
            if (isNew) {
                ApiClient.getInstance().createItem(req);
                lblStatus.setText("Đã tạo vật phẩm: " + saved.getName());
            } else {
                ApiClient.getInstance().updateItem(saved.getId(), req);
                lblStatus.setText("Đã cập nhật vật phẩm: " + saved.getName());
            }
        } catch (ApiClient.ApiException e) {
            lblStatus.setText((isNew ? "Lỗi tạo vật phẩm: " : "Lỗi cập nhật vật phẩm: ") + e.getMessage());
            return;
        }
        loadItems();
    }

    /**
     * Dựng {@link Dto.CreateItemRequest} từ entity {@link Item} để gửi REST.
     * <p>
     * Tuỳ subclass ({@link Art}/{@link Electronics}/{@link Vehicle}) mà điền
     * các trường chuyên biệt (nghệ sĩ, hãng, năm sản xuất, ...) tương ứng;
     * các trường không thuộc loại đó được bỏ {@code null}.
     * </p>
     *
     * @param it entity vật phẩm cần gửi lên server
     * @return DTO request đầy đủ cho cả 3 loại vật phẩm
     */
    private Dto.CreateItemRequest buildCreateRequest(Item it) {
        String sellerId = currentUser != null ? currentUser.getId() : null;
        String category = it.getCategory();
        String artist = null, medium = null;
        Integer artYear = null;
        String brand = null, eModel = null;
        Integer warranty = null;
        String make = null, vModel = null;
        Integer vYear = null, mileage = null;

        if (it instanceof Art a) { artist = a.getArtist(); artYear = a.getYear(); medium = a.getMedium(); }
        else if (it instanceof Electronics e) { brand = e.getBrand(); eModel = e.getModel(); warranty = e.getWarrantyMonths(); }
        else if (it instanceof Vehicle v) { make = v.getMake(); vModel = v.getModel(); vYear = v.getYear(); mileage = v.getMileage(); }

        return new Dto.CreateItemRequest(
                sellerId, it.getName(), it.getDescription(), it.getImageUrl(),
                it.getCondition(), category,
                artist, artYear, medium,
                brand, eModel, warranty,
                make, vModel, vYear, mileage
        );
    }

    /**
     * Tìm vật phẩm trong kho theo id.
     *
     * @param id id của vật phẩm cần tìm
     * @return vật phẩm khớp đầu tiên, hoặc {@code null} nếu không có
     */
    private Item findItemById(String id) {
        return ITEM_STORE.stream().filter(i -> i.getId().equals(id)).findFirst().orElse(null);
    }

    /**
     * Quay về màn hình chính, giữ nguyên người dùng đang đăng nhập và trạng
     * thái cửa sổ (fullscreen/maximize).
     */
    @FXML
    private void handleBack() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
            Parent root = loader.load();

            MainController main = loader.getController();
            main.setCurrentUser(currentUser);

            Stage stage = (Stage) tableItems.getScene().getWindow();
            stage.setTitle("Auction System");

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblStatus.setText("Không quay lại được: " + e.getMessage());
        }
    }

    /**
     * Đăng xuất và đưa người dùng quay về màn hình đăng nhập.
     * <p>
     * Tắt fullscreen/maximize trước khi chuyển scene để cửa sổ login
     * (cố định kích thước) không bị căng lệch.
     * </p>
     *
     * @throws IOException nếu không thể tải {@code login.fxml}
     */
    @FXML
    private void handleLogout() throws IOException {
        Parent root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
        Stage stage = (Stage) tableItems.getScene().getWindow();
        if (stage.isFullScreen())  stage.setFullScreen(false);
        if (stage.isMaximized())   stage.setMaximized(false);
        stage.setScene(new Scene(root));
        stage.setTitle("Auction System - Đăng nhập");
        stage.setResizable(false);
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    /**
     * Sinh ID mới cho vật phẩm (dùng khi form ở chế độ Thêm mới).
     *
     * @return chuỗi UUID duy nhất
     */
    public static String newId() {
        return UUID.randomUUID().toString();
    }

    /**
     * Bản ghi đại diện cho một hàng trong bảng danh sách vật phẩm.
     *
     * @param id            mã vật phẩm (UUID đầy đủ)
     * @param name          tên vật phẩm
     * @param category      danh mục (ART, ELECTRONICS, VEHICLE)
     * @param condition     tình trạng
     * @param auctionStatus trạng thái đấu giá (Chưa đấu, Đang đấu, Đã bán, ...)
     */
    public record ItemRow(
            String id,
            String name,
            String category,
            String condition,
            String auctionStatus
    ) {}
}
