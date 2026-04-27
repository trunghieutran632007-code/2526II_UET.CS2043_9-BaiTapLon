package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;
/*
Lớp trừu tượng (abstract class) đại diện cho một thực thể cơ bản trong hệ thống.
Đóng vai trò là lớp cha cao nhất cung cấp các thuộc tính định danh chung.
 */
public abstract class Entity {
    private String id;
    private LocalDateTime createdAt;
    /**
     Hàm khởi tạo đối tượng Entity.
     @param id        Mã định danh duy nhất của thực thể.
     @param createdAt Thời gian tạo thực thể. Nếu truyền null, sẽ lấy thời gian hiện tại của hệ thống.
     */
    public Entity(String id, LocalDateTime createdAt) {
        this.id = id;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
    }
    // Các hàm getter
    public String getId() {
        return id;
    }
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    public abstract void printInfo();
}