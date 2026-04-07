package uet.cs2043_9.group17;

public class ArtFactory implements ItemFactory {
    @Override
    public Item createItem(String name, String description, String imageUrl, String condition, String artist, int year, String medium){
        return new Art(name, description, imageUrl, condition, artist, year, medium);
    }
}
