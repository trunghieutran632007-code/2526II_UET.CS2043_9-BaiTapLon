package uet.cs2043_9.group17;

import java.time.LocalDateTime;
import java.util.UUID;

public class ArtFactory implements ItemFactory {
    private final String name;
    private final String description;
    private final String imageUrl;
    private final String condition;
    private final String artist;
    private final int year;
    private final String medium;

    public ArtFactory(String name, String description, String imageUrl, String condition,
                      String artist, int year, String medium) {
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
        this.condition = condition;
        this.artist = artist;
        this.year = year;
        this.medium = medium;
    }

    @Override
    public Item createItem() {
        String id = UUID.randomUUID().toString();
        LocalDateTime createdAt = LocalDateTime.now();
        return new Art(id, createdAt, name, description, imageUrl, condition, artist, year, medium);
    }
}
