package uet.cs2043_9.group17.model.entity;

import java.time.LocalDateTime;

public abstract class Item extends Entity {
    private String name;
    private String description;
    private String imageUrl;
    private String condition;
    public Item(String id, LocalDateTime createdAt, String name, String description, String imageUrl, String condition) {
        super(id,createdAt);
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
        this.condition = condition;
    }
    public String getCategory(){return "";}
    public String getDescription() {
        return this.description;
    }
    public String getName() {
        return name;
    }
    public String getCondition() {
        return condition;
    }
    public String getImageUrl() {
        return imageUrl;
    }
    public abstract void printInfo();
}