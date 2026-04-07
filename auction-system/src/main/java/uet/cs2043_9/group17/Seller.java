package uet.cs2043_9.group17;
import java.util.List;
class Seller extends User{
    private List<Item> listedItems;
    private double rating;
    public Seller(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition,List<Item> listedItems, double rating) {
        super(id, createdAt, name, description, imageURL, condition);
        this.listedItems = listedItems;
        this.rating = rating;
    }
    public void listedItems(item: Item){
        try{
            listedItems.add(item);
        }
    }
}
