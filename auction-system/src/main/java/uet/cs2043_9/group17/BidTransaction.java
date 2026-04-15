package uet.cs2043_9.group17;
import java.time.LocalDateTime;
import java.util.UUID;

public class BidTransaction {
    private String transactionId;
    private double amount;
    private LocalDateTime timestamp;
    private boolean isAutoBid;
    private String status;        // gia tri co the la "PENDING","VALID","OUTBID"

    //thuoc tinh tham chieu
    private Bidder bidder;     // luot bid nay do ai dat

    //Constructer
    public BidTransaction(Bidder bidder, double amount, boolean isAutoBid, String status){
        this.transactionId = UUID.randomUUID().toString(); // tu dong sinh ID duy nhat
        this.bidder = bidder;
        this.amount = amount;
        this.isAutoBid = isAutoBid;
        this.status = status;
        this.timestamp = LocalDateTime.now();  //ghi nhan thoi gian luc dat
    }

    //Getter
    public double getAmount(){
        return amount;
    }

    public String getTransactionId(){
        return transactionId;
    }

    public LocalDateTime getTimestamp(){
        return timestamp;
    }

    public String getStatus(){
        return status;
    }

    public boolean isAutoBid(){
        return isAutoBid;
    }

    //cac ham phu tro
    public Bidder getBidder(){
        return bidder;
    }

    public void setStatus(String status){
        this.status = status;
    }
}


