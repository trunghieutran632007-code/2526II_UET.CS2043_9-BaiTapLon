package uet.cs2043_9.group17;

public class VehicleFactory implements ItemFactory {
    @Override
    public Item createItem(String name, String description, String imageUrl, String condition, String make, String model, int year, int mileage){
        return new Vehicle(name, description, imageUrl, condition, make, model, year, mileage );
    }
}
