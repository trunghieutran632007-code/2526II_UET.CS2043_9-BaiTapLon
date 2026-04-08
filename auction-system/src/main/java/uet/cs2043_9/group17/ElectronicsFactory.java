package uet.cs2043_9.group17;

import java.time.LocalDateTime;
import java.util.UUID;

public class ElectronicsFactory implements ItemFactory {
    private final String name;
    private final String description;
    private final String imageUrl;
    private final String condition;
    private final String brand;
    private final String model;
    private final int warrantyMonths;

    public ElectronicsFactory(String name, String description, String imageUrl, String condition,
                              String brand, String model, int warrantyMonths) {
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
        this.condition = condition;
        this.brand = brand;
        this.model = model;
        this.warrantyMonths = warrantyMonths;
    }

    @Override
    public Item createItem() {
        String id = UUID.randomUUID().toString();
        LocalDateTime createdAt = LocalDateTime.now();
        return new Electronics(id, createdAt, name, description, imageUrl, condition, brand, model, warrantyMonths);
    }
}
