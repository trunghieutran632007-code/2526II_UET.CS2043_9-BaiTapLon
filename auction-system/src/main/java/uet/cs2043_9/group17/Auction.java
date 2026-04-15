package uet.cs2043_9.group17;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.time.Duration;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class Auction implements Subject {
    //thuộc tính
    private String auctionId;
    private double startPrice;
    private double currentPrice;
    private double reservePrice;
    private AuctionStatus status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    //các mối quan hệ
    private Bidder currentLeader;
    private List<BidTransaction> bids;
    private List<Observer> observers;
    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> closeTask;
    private Item item;
    private Seller seller;

    // Constructer
    public Auction(String auctionId, double startPrice, double reservePrice, LocalDateTime startTime, LocalDateTime endTime) {
        this.auctionId = auctionId;
        this.startPrice = startPrice;
        this.currentPrice = startPrice;
        this.reservePrice = reservePrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.bids = new ArrayList<>();
        this.observers = new ArrayList<>();


        //trang thai ban dau
        this.status = AuctionStatus.OPEN;
    }
    @Override
    public void addObserver(Observer o){
        observers.add(o);
    }
    @Override
    public void removeObserver(Observer o){
        observers.remove(o);
    }
    @Override
    public void notifyObservers() {
        for (Observer o : observers) {
            o.update(this);
        }
    }

    // Dung ScheduledExecutorService de tu dong goi close() khi het gio
    private void scheduleCloseTask(){
        long delayMillis = Duration.between(LocalDateTime.now(), endTime).toMillis();
        if (delayMillis > 0) {
            // hen gio sau khoang delayMillis se tu dong chay ham close()
            closeTask = scheduler.schedule(this::close, delayMillis, TimeUnit.MILLISECONDS);
        } else {
            close();// neu qua gio thi dong luon
        }
    }


    // xu li dat gia(da luong)
    public synchronized boolean placeBid(Bidder b, double amt) {
        // kiem tra hop le de dau gia
        // chi cho dat gia khi dang running
        if (this.status != AuctionStatus.RUNNING) {
            System.out.println("Buoi dau gia chua bat dau hoac da dong !");
            return false;
        }
        if (LocalDateTime.now().isAfter(this.endTime)){
            close();
            return false;
        }
        if (amt <= this.currentPrice){
            System.out.println("Gia dat cuoc ("+ amt +") phai lon hon gia hien tai ");
            return false;
        }
        this.currentPrice = amt;
        this.currentLeader = b;
        //luu lai lich su
        BidTransaction newBid = new BidTransaction(b, amt, false, "VALID");
        this.bids.add(newBid);

        //thong bao cho nguoi xem
        notifyObservers();
        return true;
    }
    //dong phien dau gia
    public void close(){
        if (this.status == AuctionStatus.RUNNING){
            if (this.currentPrice >= this.reservePrice && this.currentLeader != null){
                this.status = AuctionStatus.FINISHED;
                System.out.println("dau gia thanh cong, nguoi thang la "+ this.currentLeader.getUsername());
            }else{
                this.status = AuctionStatus.CANCELED;
                System.out.println("dau gia that bai do khong dat gia san an");
            }
            notifyObservers(); // thong bao trang thai ket thuc
        }
    }
    //gia han thoi gian
    public void extendTime(int seconds){
        this.endTime = this.endTime.plusSeconds(seconds);
        System.out.println("da gia han them" + seconds+ "giay");
        notifyObservers(); // bao de cap nhat lai dong ho dem nguoc
    }
     // lay nguoi thang
    public Bidder getWinner(){
        if(this.status == AuctionStatus.FINISHED || this.status == AuctionStatus.PAID ){
            return this.currentLeader;
        }
        return null; // neu buoi dau gia chua ket thuc hoac bi huy
    }
    //lay trang thai hien tai

    public AuctionStatus getStatus() {
        return this.status;
    }
}
