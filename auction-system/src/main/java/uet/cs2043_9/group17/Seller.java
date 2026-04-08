package uet.cs2043_9.group17;
import java.time.LocalDateTime;
import java.util.List;
class Seller extends User{
    private List<Item> listedItems;
    private double rating;
    public Seller(String id, LocalDateTime createdAt, String name, String description, String imageURL, String condition, List<Item> listedItems, double rating) {
        super(id, createdAt, name, description, imageURL, condition);
        this.listedItems = listedItems;
        this.rating = rating;
    }
    public void listItems(Item item){
        listedItems.add(item);
    }
    public void removeItem(Item item){
        listedItems.remove(item);
    }
    public double getRating(){
        return rating;
    }
    public void printInfo(){
    }
    public String getRole(){
        return "Seller";
    }
    public Auction createAuction(Item item,double price,LocalDateTime date){
        return null;
    }

}
