package uet.cs2043_9.group17;

import java.util.List;

public class Bidder extends User implements Observer{
    private double walletBalance;
    private List<BidTransaction> bidHistory;


    @Override
    public void update(Auction a) {

    }

    public void setWalletBalance(double walletBalance) {
        this.walletBalance = walletBalance;
    }

    public double getWalletBalance() {
        return walletBalance;
    }

    @Override
    public void printInfo() {
        
    }
}