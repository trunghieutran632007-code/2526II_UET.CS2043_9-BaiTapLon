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
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import uet.cs2043_9.group17.factory.ArtFactory;
import uet.cs2043_9.group17.factory.ElectronicsFactory;
import uet.cs2043_9.group17.factory.ItemFactory;
import uet.cs2043_9.group17.factory.VehicleFactory;
import uet.cs2043_9.group17.model.entity.Art;
import uet.cs2043_9.group17.model.entity.Electronics;
import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.model.entity.Vehicle;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;

/**
 * Lớp điều khiển form Thêm/Sửa vật phẩm dùng chung cho cả 3 loại
 * (Art, Electronics, Vehicle).
 * <p>
 * Khi {@link #setItemToEdit(Item)} truyền vào {@code null}, form ở chế độ
 * <b>Thêm mới</b>; khi truyền vào một {@link Item} cụ thể, form ở chế độ
 * <b>Sửa</b> và sẽ tự nạp dữ liệu hiện có vào các trường.
 * </p>
 *
 * @author Nhóm 17 - CS2043
 * @version 1.0
 */
public class ItemFormController implements Initializable {

    @FXML private Label lblTitle;
    @FXML private Label lblError;

    @FXML private ComboBox<String> cmbCategory;
    @FXML private TextField txtName;
    @FXML private TextArea  txtDescription;
    @FXML private TextField txtImageUrl;
    @FXML private ImageView imgPreview;
    @FXML private ComboBox<String> cmbCondition;

    @FXML private StackPane stackDetails;
    @FXML private VBox paneArt;
    @FXML private VBox paneElectronics;
    @FXML private VBox paneVehicle;

    @FXML private TextField txtArtist;
    @FXML private Spinner<Integer> spnArtYear;
    @FXML private ComboBox<String> cmbMedium;

    @FXML private TextField txtBrand;
    @FXML private TextField txtElecModel;
    @FXML private Spinner<Integer> spnWarranty;

    @FXML private TextField txtMake;
    @FXML private TextField txtVehModel;
    @FXML private Spinner<Integer> spnVehYear;
    @FXML private Spinner<Integer> spnMileage;

    @FXML private Button btnSave;
    @FXML private Label lblWelcome;

    private User currentUser;
    private Item itemToEdit;
    private BiConsumer<Item, Boolean> onSave;

    private static final String CAT_ART = "ART";
    private static final String CAT_ELE = "ELECTRONICS";
    private static final String CAT_VEH = "VEHICLE";

    /**
     * Khởi tạo các thành phần tĩnh của form ngay sau khi FXML được nạp.
     * <p>
     * Thiết lập danh sách lựa chọn cho 3 ComboBox (loại, tình trạng, chất liệu),
     * khoảng giá trị + giá trị mặc định cho 4 Spinner (năm sáng tác, năm xe,
     * tháng bảo hành, số km), đồng thời gắn listener để: (1) chuyển panel
     * chi tiết khi đổi loại vật phẩm, (2) cập nhật preview khi đổi URL ảnh.
     * </p>
     *
     * @param url đường dẫn tài nguyên FXML
     * @param rb  gói tài nguyên ngôn ngữ
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        cmbCategory.setItems(FXCollections.observableArrayList(CAT_ART, CAT_ELE, CAT_VEH));
        cmbCondition.setItems(FXCollections.observableArrayList(
                "Mới 100%", "Như mới", "Tốt", "Đã qua sử dụng", "Cần sửa chữa"
        ));
        cmbMedium.setItems(FXCollections.observableArrayList(
                "Sơn dầu", "Màu nước", "Acrylic", "Mực nho", "Tượng đồng", "Tượng gỗ", "Khác"
        ));

        int currentYear = Year.now().getValue();
        spnArtYear.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1800, currentYear, currentYear));
        spnVehYear.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1950, currentYear + 1, currentYear));
        spnWarranty.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 120, 0));
        spnMileage.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 1_000_000, 0, 1000));

        cmbCategory.valueProperty().addListener((obs, oldV, newV) -> switchDetailPane(newV));

        // Tự cập nhật ô preview khi URL/đường dẫn ảnh thay đổi
        txtImageUrl.textProperty().addListener((obs, oldV, newV) -> updateImagePreview(newV));
    }

    /**
     * Truyền người dùng đang đăng nhập sang form và cập nhật lời chào ở header.
     *
     * @param user người dùng hiện tại (thường là Seller)
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        if (lblWelcome != null && user != null) {
            lblWelcome.setText("Xin chào, " + user.getUsername() + "  [" + user.getRole() + "]");
        }
    }

    /**
     * Bật chế độ Sửa với vật phẩm sẵn có, hoặc Thêm mới nếu truyền {@code null}.
     *
     * @param item vật phẩm cần sửa, hoặc {@code null} để thêm mới
     */
    public void setItemToEdit(Item item) {
        this.itemToEdit = item;
        if (item == null) {
            lblTitle.setText("Thêm vật phẩm mới");
            cmbCategory.setValue(CAT_ELE);
            cmbCategory.setDisable(false);
        } else {
            lblTitle.setText("Sửa vật phẩm");
            cmbCategory.setValue(item.getCategory());
            cmbCategory.setDisable(true);
            fillFromItem(item);
        }
    }

    /**
     * Đăng ký callback được gọi khi người dùng lưu thành công.
     *
     * @param onSave hàm nhận (Item đã lưu, isNew) — {@code true} nếu là thêm mới
     */
    public void setOnSave(BiConsumer<Item, Boolean> onSave) {
        this.onSave = onSave;
    }

    /**
     * Hiển thị panel chi tiết tương ứng với loại vật phẩm đang chọn,
     * đồng thời ẩn 2 panel còn lại (kèm {@code setManaged(false)} để không
     * chiếm khoảng trắng trong layout).
     *
     * @param category mã danh mục: {@link #CAT_ART}, {@link #CAT_ELE}, {@link #CAT_VEH}
     */
    private void switchDetailPane(String category) {
        boolean isArt = CAT_ART.equals(category);
        boolean isEle = CAT_ELE.equals(category);
        boolean isVeh = CAT_VEH.equals(category);

        paneArt.setVisible(isArt);
        paneArt.setManaged(isArt);
        paneElectronics.setVisible(isEle);
        paneElectronics.setManaged(isEle);
        paneVehicle.setVisible(isVeh);
        paneVehicle.setManaged(isVeh);
    }

    /**
     * Đổ dữ liệu của một {@link Item} hiện có vào các ô nhập tương ứng
     * trên form (chế độ Sửa).
     * <p>
     * Tuỳ subclass mà điền vào các trường chuyên biệt: Art → nghệ sĩ + chất liệu;
     * Electronics → hãng + thời hạn bảo hành; Vehicle → hãng + model + năm + km.
     * Một số trường không có getter trong entity (vd {@code year} của Art) sẽ
     * giữ nguyên giá trị mặc định của Spinner.
     * </p>
     *
     * @param item vật phẩm cần lấy dữ liệu để fill lên form
     */
    private void fillFromItem(Item item) {
        txtName.setText(item.getName());
        txtDescription.setText(item.getDescription());
        txtImageUrl.setText(item.getImageUrl());
        cmbCondition.setValue(item.getCondition());

        if (item instanceof Art art) {
            txtArtist.setText(art.getArtist());
            cmbMedium.setValue(art.getMedium());
            // year private trong Art — không có getter, bỏ qua khi sửa (giữ giá trị hiện tại spinner)
        } else if (item instanceof Electronics ele) {
            txtBrand.setText(ele.getBrand());
            txtElecModel.setText("");                       // model private không có getter
            spnWarranty.getValueFactory().setValue(ele.getWarrantyMonths());
        } else if (item instanceof Vehicle veh) {
            txtMake.setText(veh.getMake());
            txtVehModel.setText(veh.getModel());
            spnVehYear.getValueFactory().setValue(veh.getYear());
            spnMileage.getValueFactory().setValue(veh.getMileage());
        }
    }

    /**
     * Mở hộp thoại {@link FileChooser} để người dùng chọn file ảnh từ máy.
     * <p>
     * Lọc theo các đuôi ảnh phổ biến (png/jpg/jpeg/gif/bmp). Nếu người dùng
     * chọn file, đường dẫn được chuyển sang dạng {@code file://} URI và
     * gán vào {@code txtImageUrl} — listener trên ô này sẽ tự cập nhật preview.
     * </p>
     */
    @FXML
    private void handleChooseImage() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Chọn ảnh vật phẩm");
        fc.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Hình ảnh", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp")
        );
        Stage stage = (Stage) txtImageUrl.getScene().getWindow();
        File f = fc.showOpenDialog(stage);
        if (f != null) {
            txtImageUrl.setText(f.toURI().toString());
        }
    }

    /**
     * Xoá URL ảnh hiện tại trong form (listener sẽ tự xoá preview).
     */
    @FXML
    private void handleClearImage() {
        txtImageUrl.clear();
    }

    /**
     * Cập nhật vùng xem trước ảnh theo URL/đường dẫn đầu vào.
     * <p>
     * URL rỗng hoặc lỗi đều hiển thị preview trống — không ném ngoại lệ
     * để form vẫn dùng được khi người dùng đang gõ dở URL.
     * </p>
     *
     * @param url URL hoặc {@code file://} URI của ảnh
     */
    private void updateImagePreview(String url) {
        if (imgPreview == null) return;
        if (url == null || url.isBlank()) {
            imgPreview.setImage(null);
            return;
        }
        try {
            imgPreview.setImage(new Image(url, 340, 220, true, true, true));
        } catch (Exception ex) {
            imgPreview.setImage(null);
        }
    }

    /**
     * Xử lý sự kiện khi người dùng bấm "Lưu".
     * <p>
     * Gọi {@link #validate()} để kiểm tra đầu vào; nếu hợp lệ, dựng
     * {@link Item} qua {@link #buildItem(String)} (đúng subclass), gọi
     * callback {@link #onSave} (nếu có) rồi quay về danh sách.
     * </p>
     */
    @FXML
    private void handleSave() {
        lblError.setText("");
        String err = validate();
        if (err != null) {
            lblError.setText(err);
            return;
        }

        String category = cmbCategory.getValue();
        Item newItem = buildItem(category);

        if (onSave != null) {
            onSave.accept(newItem, itemToEdit == null);
        }
        backToList();
    }

    /**
     * Kiểm tra hợp lệ toàn bộ dữ liệu nhập trên form.
     * <p>
     * Kiểm tra các trường chung (loại, tên, tình trạng) trước, sau đó kiểm tra
     * các trường chuyên biệt theo loại đã chọn (Art: nghệ sĩ + chất liệu;
     * Electronics: hãng + model; Vehicle: hãng + model).
     * </p>
     *
     * @return chuỗi thông báo lỗi đầu tiên gặp phải, hoặc {@code null} nếu hợp lệ
     */
    private String validate() {
        if (cmbCategory.getValue() == null)         return "Vui lòng chọn loại vật phẩm.";
        if (txtName.getText().trim().isEmpty())     return "Vui lòng nhập tên vật phẩm.";
        if (cmbCondition.getValue() == null)        return "Vui lòng chọn tình trạng.";

        switch (cmbCategory.getValue()) {
            case CAT_ART -> {
                if (txtArtist.getText().trim().isEmpty()) return "Vui lòng nhập tên nghệ sĩ.";
                if (cmbMedium.getValue() == null)         return "Vui lòng chọn chất liệu.";
            }
            case CAT_ELE -> {
                if (txtBrand.getText().trim().isEmpty())     return "Vui lòng nhập hãng.";
                if (txtElecModel.getText().trim().isEmpty()) return "Vui lòng nhập model.";
            }
            case CAT_VEH -> {
                if (txtMake.getText().trim().isEmpty())     return "Vui lòng nhập hãng.";
                if (txtVehModel.getText().trim().isEmpty()) return "Vui lòng nhập model.";
            }
        }
        return null;
    }

    /**
     * Dựng đối tượng {@link Item} mới từ dữ liệu form, dùng Factory tương ứng.
     * Nếu đang ở chế độ Sửa, giữ nguyên ID và thời gian tạo gốc.
     */
    private Item buildItem(String category) {
        String name    = txtName.getText().trim();
        String desc    = txtDescription.getText().trim();
        String imgUrl  = txtImageUrl.getText().trim();
        String cond    = cmbCondition.getValue();

        ItemFactory factory = switch (category) {
            case CAT_ART -> new ArtFactory(name, desc, imgUrl, cond,
                    txtArtist.getText().trim(),
                    spnArtYear.getValue(),
                    cmbMedium.getValue());
            case CAT_ELE -> new ElectronicsFactory(name, desc, imgUrl, cond,
                    txtBrand.getText().trim(),
                    txtElecModel.getText().trim(),
                    spnWarranty.getValue());
            case CAT_VEH -> new VehicleFactory(name, desc, imgUrl, cond,
                    txtMake.getText().trim(),
                    txtVehModel.getText().trim(),
                    spnVehYear.getValue(),
                    spnMileage.getValue());
            default -> throw new IllegalStateException("Loại vật phẩm không hợp lệ: " + category);
        };

        Item built = factory.createItem();
        if (itemToEdit != null) {
            return rebuildWithSameId(category, built, itemToEdit.getId(), itemToEdit.getCreatedAt());
        }
        return built;
    }

    /**
     * Tái dựng lại Item với ID và createdAt gốc (vì Factory luôn sinh ID mới).
     */
    private Item rebuildWithSameId(String category, Item built, String id, LocalDateTime createdAt) {
        return switch (category) {
            case CAT_ART -> {
                Art a = (Art) built;
                yield new Art(id, createdAt, a.getName(), a.getDescription(), a.getImageUrl(),
                        a.getCondition(), a.getArtist(), spnArtYear.getValue(), a.getMedium());
            }
            case CAT_ELE -> {
                Electronics e = (Electronics) built;
                yield new Electronics(id, createdAt, e.getName(), e.getDescription(), e.getImageUrl(),
                        e.getCondition(), e.getBrand(), txtElecModel.getText().trim(), e.getWarrantyMonths());
            }
            case CAT_VEH -> {
                Vehicle v = (Vehicle) built;
                yield new Vehicle(id, createdAt, v.getName(), v.getDescription(), v.getImageUrl(),
                        v.getCondition(), v.getMake(), v.getModel(), v.getYear(), v.getMileage());
            }
            default -> built;
        };
    }

    /**
     * Huỷ thao tác, không lưu thay đổi và quay về màn hình danh sách vật phẩm.
     */
    @FXML
    private void handleCancel() {
        backToList();
    }

    /**
     * Tải lại {@code seller-items.fxml} và chuyển scene về màn hình danh sách
     * vật phẩm, giữ nguyên {@link User} hiện tại và trạng thái cửa sổ.
     */
    private void backToList() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/seller-items.fxml"));
            Parent root = loader.load();

            SellerItemsController list = loader.getController();
            list.setCurrentUser(currentUser);

            Stage stage = (Stage) btnSave.getScene().getWindow();
            stage.setTitle("Vật phẩm của tôi");

            if (stage.isFullScreen() || stage.isMaximized()) {
                stage.getScene().setRoot(root);
            } else {
                stage.setScene(new Scene(root));
                stage.sizeToScene();
                stage.centerOnScreen();
            }
        } catch (IOException e) {
            lblError.setText("Không quay lại được: " + e.getMessage());
        }
    }
}
