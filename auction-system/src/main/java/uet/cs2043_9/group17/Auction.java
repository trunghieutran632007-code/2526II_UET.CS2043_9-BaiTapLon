//package uet.cs2043_9.group17;
//
//import java.time.LocalDateTime;
//import java.util.ArrayList;
//import java.util.List;
//
//public class Auction implements Subject {
//    //thuộc tính
//    private String auctionId;
//    private double startPrice;
//    private double currentPrice;
//    private double reservePrice;
//    private AuctionStatus status;
//    private LocalDateTime startTime;
//    private LocalDateTime endTime;
//
//    //các mối quan hệ
//    private Bidder currentLeader;
//    private List<BidTransaction> bids;
//    private List<Observer> observers;
//
//
//    // Constructer
//    public Auction(String auctionId, double startPrice, double reservePrice, LocalDateTime startTime, LocalDateTime endTime) {
//        this.auctionId = auctionId;
//        this.startPrice = startPrice;
//        this.currentPrice = startPrice;
//        this.reservePrice = reservePrice;
//        this.startTime = startTime;
//        this.endTime = endTime;
//        this.bids = new ArrayList<>();
//        this.observers = new ArrayList<>();
//
//        //trang thai ban dau
//        this.status = AuctionStatus.OPEN;
//    }
//    @Override
//    public void addObserver(Observer o){
//        observers.add(o);
//    }
//    @Override
//    public void removerObserver(Observer o){
//        observers.remove(o);
//    }
//    @Override
//    public void notifyObserver() {
//        for (Observer o : observers) {
//            o.update(this);
//        }
//    }
//    public boolean placeBid(Bidder b, double amt) {
//        // kiem tra hop le de dau gia
//        if (this.status != AuctionStatus.RUNNING) {
//            System.out.println("Buoi dau gia chua bat dau hoac da dong !");
//            return false;
//        }
//        if (LocalDateTime.now().isAfter(this.endTime)){
//            close();
//            return false;
//        }
//        if (amt <= this.currentPrice){
//            System.out.println("Gia dat cuoc ("+ amt +") phai lon hon gia hien tai ");
//            return false;
//        }
//        this.currentPrice = amt;
//        this.currentLeader = b;
//        //luu lai lich su
//        BidTransaction newBid = new BidTransaction(this.auctionId,amt,LocalDateTime.now(),false,"VALID");
//        this.bids.add(newBid);
//
//        //thong bao cho nguoi xem
//        notifyObserver();
//        return true;
//    }
//    //dong phien dau gia
//    public void close(){
//        if (this.status == AuctionStatus.RUNNING){
//            if (this.currentPrice >= this.reservePrice && this.currentLeader != null){
//                this.status = AuctionStatus.FINISHED;
//                System.out.println("dau gia thanh cong, nguoi thang la "+ this.currentLeader.getUsername());
//            }else{
//                this.status = AuctionStatus.CANCELED;
//                System.out.println("dau gia that bai do khong dat gia san an");
//            }
//            notifyObserver(); // thong bao trang thai ket thuc
//        }
//    }
//    //gia han thoi gian
//    public void extendTime(int seconds){
//        this.endTime = this.endTime.plusSeconds(seconds);
//        System.out.println("da gia han them" + seconds+ "giay");
//        notifyObserver(); // bao de cap nhat lai dong ho dem nguoc
//    }
//     // lay nguoi thang
//    public Bidder getWinner(){
//        if(this.status == AuctionStatus.FINISHED || this.status == AuctionStatus.PAID ){
//            return this.currentLeader;
//        }
//        return null; // neu buoi dau gia chua ket thuc hoac bi huy
//    }
//    //lay trang thai hien tai
//
//    public AuctionStatus getStatus() {
//        return this.status;
//    }
//}
