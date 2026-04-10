package uet.cs2043_9.group17;
import java.time.LocalDateTime;

public class AutoBidConfig implements Comparable<AutoBidConfig> {
    private double maxBid;
    private double increment;
    private LocalDateTime registeredAt;

    //thuoc tinh tham chieu(1 Bidder co 1 cau hinh AutoBid)
    private Bidder bidder;

    //Constructer
    public AutoBidConfig(Bidder bidder, double maxBid, double increment){
        this.bidder = bidder;
        this.maxBid = maxBid;
        this.increment = increment;
        this.registeredAt = LocalDateTime.now();  // danh dau thoi diem dang ky tu donh
    }

    //Getter
    public double getMaxBid(){
        return maxBid;
    }

    public double getIncrement(){
        return increment;
    }

    public LocalDateTime getRegisteredAt(){
        return registeredAt;
    }

    public Bidder getBidder(){
        return bidder;
    }

    //Logic so sanh (danh cho PriorityQueue)
    @Override
    public int compareTo(AutoBidConfig other){
        // So sánh thời gian đăng ký:
        // Nếu this.registeredAt TRƯỚC other.registeredAt -> trả về số âm (ưu tiên lên đầu hàng đợi)
        return this.registeredAt.compareTo(other.registeredAt);
    }
}
