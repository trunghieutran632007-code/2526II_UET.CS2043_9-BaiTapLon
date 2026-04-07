package uet.cs2043_9.group17;

public class ElectronicsFactory implements ItemFactory {
    @Override
    public Item createItem(String name, String description, String imageUrl, String condition, String brand, String model, int warrantyMonths) {
        return new Electronics(name, description, imageUrl, condition, brand, model, warrantyMonths);
    }
}
