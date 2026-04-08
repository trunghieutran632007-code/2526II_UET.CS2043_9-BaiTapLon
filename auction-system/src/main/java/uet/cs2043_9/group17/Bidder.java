package uet.cs2043_9.group17;

import java.time.LocalDateTime;

public class Bidder extends User implements Observer{
    private double walletBalance;
    private List<BidTransaction> bidHistory;
    public Bidder(String id, LocalDateTime createdAt,String username,String email,String passwordHash,String role,double walletBalance,List<BidTransaction> bidHistory) {
        super(id,createdAt,username,email,passwordHash,role);
        this.walletBalance=walletBalance;
        this.bidHistory=bidHistory;
    }
    public boolean placeBid(Auction a,double amt){

    }
    public void setAutoBid(Auction a,double amt){}
    public double getWalletBalance() {
        return walletBalance;
    }

    public List<BidTransaction> getBidHistory() {
        return bidHistory;
    }
    public void update(Auction a){

    }
    public void printInfo(){

    }
    public String getRole(){
        return "BIDDER";
    }
}