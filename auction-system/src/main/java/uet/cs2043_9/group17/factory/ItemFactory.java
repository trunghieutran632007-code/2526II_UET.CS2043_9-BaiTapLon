package uet.cs2043_9.group17.factory;

import uet.cs2043_9.group17.model.entity.Item;

/**
 * Interface định nghĩa hợp đồng cho mẫu thiết kế Factory Method.
 * <p>
 * Mọi lớp Factory cụ thể (như {@link uet.cs2043_9.group17.factory.ArtFactory},
 * {@link uet.cs2043_9.group17.factory.ElectronicsFactory},
 * {@link uet.cs2043_9.group17.factory.VehicleFactory}) đều phải triển khai
 * interface này để cung cấp cách khởi tạo một đối tượng {@link Item} cụ thể
 * mà không cần lộ logic khởi tạo cho người dùng.
 * </p>
 * <p>
 * Mục đích: tách biệt việc tạo đối tượng khỏi việc sử dụng đối tượng,
 * giúp dễ mở rộng khi có thêm loại sản phẩm mới.
 * </p>
 */
public interface ItemFactory {

    /**
     * Tạo và trả về một đối tượng {@link Item} mới.
     * <p>
     * Mỗi Factory cụ thể sẽ tự quyết định loại {@link Item} con
     * (Art, Electronics, Vehicle, …) cần được sinh ra.
     * </p>
     *
     * @return một đối tượng {@link Item} đã được khởi tạo đầy đủ thuộc tính
     */
    Item createItem();
}
