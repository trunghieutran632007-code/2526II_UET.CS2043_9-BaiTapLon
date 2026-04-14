package uet.cs2043_9.group17;

import java.time.LocalDateTime;
import java.util.UUID;

public class VehicleFactory implements ItemFactory {
    private final String name;
    private final String description;
    private final String imageUrl;
    private final String condition;
    private final String make;
    private final String model;
    private final int year;
    private final int mileage;

    public VehicleFactory(String name, String description, String imageUrl, String condition,
                          String make, String model, int year, int mileage) {
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
        this.condition = condition;
        this.make = make;
        this.model = model;
        this.year = year;
        this.mileage = mileage;
    }

    @Override
    public Item createItem() {
        String id = UUID.randomUUID().toString();
        LocalDateTime createdAt = LocalDateTime.now();
        return new Vehicle(id, createdAt, name, description, imageUrl, condition, make, model, year, mileage);
    }
}
