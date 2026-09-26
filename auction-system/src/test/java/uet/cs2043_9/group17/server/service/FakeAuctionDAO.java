package uet.cs2043_9.group17.server.service;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.server.dao.AuctionDAO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/** {@link AuctionDAO} trong bộ nhớ cho test: ghi lại mọi lượt update để kiểm tra. */
class FakeAuctionDAO implements AuctionDAO {

    /** Một lượt gọi {@link #updatePriceAndLeader}. */
    record PriceWrite(String auctionId, double price, String leaderId, AuctionStatus status) { }

    final List<PriceWrite> priceWrites = new CopyOnWriteArrayList<>();
    /** Các lượt {@link #updateStatus}, dạng {@code "auctionId=STATUS"}. */
    final List<String> statusWrites = new CopyOnWriteArrayList<>();

    @Override
    public Optional<Auction> findById(String auctionId) {
        return Optional.empty();
    }

    @Override
    public List<Auction> findAll() {
        return List.of();
    }

    @Override
    public List<Auction> findByStatus(AuctionStatus status) {
        return List.of();
    }

    @Override
    public List<Auction> findBySellerId(String sellerId) {
        return List.of();
    }

    @Override
    public boolean insert(Auction auction) {
        return true;
    }

    @Override
    public boolean updatePriceAndLeader(String auctionId, double currentPrice,
                                        String currentLeaderId, AuctionStatus status) {
        priceWrites.add(new PriceWrite(auctionId, currentPrice, currentLeaderId, status));
        return true;
    }

    @Override
    public boolean updateEndTime(String auctionId, LocalDateTime newEndTime) {
        return true;
    }

    @Override
    public boolean updateStatus(String auctionId, AuctionStatus status) {
        statusWrites.add(auctionId + "=" + status);
        return true;
    }
}
