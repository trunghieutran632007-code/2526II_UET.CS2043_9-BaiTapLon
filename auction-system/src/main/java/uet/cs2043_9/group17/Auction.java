package uet.cs2043_9.group17;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Auction {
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

    private Item item;
    private User creator;

    // Constructer
    public Auction(String auctionId, double startPrice, double reservePrice, LocalDateTime startTime, LocalDateTime endTime, Item item, User creator) {
        this.auctionId = auctionId;
        this.startPrice = startPrice;
        this.currentPrice = startPrice;
        this.reservePrice = reservePrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.bids = new ArrayList<>();
        this.item = item;
        this.creator = creator;

        //trang thai ban dau
        this.status = AuctionStatus.OPEN;
    }
}
