package uet.cs2043_9.group17.server.util;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.model.entity.Art;
import uet.cs2043_9.group17.model.entity.Bidder;
import uet.cs2043_9.group17.model.entity.BidTransaction;
import uet.cs2043_9.group17.model.entity.Electronics;
import uet.cs2043_9.group17.model.entity.Item;
import uet.cs2043_9.group17.model.entity.Seller;
import uet.cs2043_9.group17.model.entity.User;
import uet.cs2043_9.group17.model.entity.Vehicle;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Data Transfer Objects cho JSON qua REST.
 * <p>
 * Tách rời khỏi entity để JSON không bị "lộ" trường nội bộ (như danh sách
 * Observer, ScheduledFuture, password hash). Cũng cho phép tiến hóa hai phía
 * (entity, JSON) độc lập.
 * </p>
 */
public final class Dto {

    private Dto() { }

    // ===== Request DTOs (client → server) =====

    public record LoginRequest(String username, String password) { }

    public record RegisterRequest(String username, String email, String password, String role) { }

    public record PlaceBidRequest(String bidderId, double amount, Boolean autoBid) { }

    public record CreateAuctionRequest(String itemId, double startPrice, double reservePrice,
                                       LocalDateTime startTime, LocalDateTime endTime) { }

    public record CreateItemRequest(String sellerId, String name, String description, String imageUrl,
                                    String condition, String category,
                                    // Art
                                    String artist, Integer artYear, String medium,
                                    // Electronics
                                    String brand, String electronicsModel, Integer warrantyMonths,
                                    // Vehicle
                                    String make, String vehicleModel, Integer vehicleYear, Integer mileage) { }

    public record UpdateRoleRequest(String newRole) { }

    public record UpdateSuspendedRequest(boolean suspended) { }

    public record AutoBidRequest(double maxBid, double increment) { }

    public record AutoBidConfigDto(String auctionId, String bidderId, String bidderUsername,
                                   double maxBid, double increment, LocalDateTime registeredAt) {
        public static AutoBidConfigDto of(String auctionId,
                                          uet.cs2043_9.group17.model.entity.AutoBidConfig c) {
            if (c == null) return null;
            String bId = c.getBidder() != null ? c.getBidder().getId() : null;
            String bUsr = c.getBidder() != null ? c.getBidder().getUsername() : null;
            return new AutoBidConfigDto(auctionId, bId, bUsr, c.getMaxBid(),
                    c.getIncrement(), c.getRegisteredAt());
        }
    }

    // ===== Response DTOs =====

    public record LoginResponse(String token, UserDto user) { }

    public record UserDto(String id, String username, String email, String role, String adminLevel,
                          LocalDateTime createdAt, boolean suspended) {
        public static UserDto of(User u) {
            if (u == null) return null;
            String level = (u instanceof uet.cs2043_9.group17.model.entity.Admin a) ? a.getAdminLevel() : null;
            return new UserDto(u.getId(), u.getUsername(), u.getEmail(), u.getRole(), level,
                    u.getCreatedAt(), u.isSuspended());
        }
    }

    public record ItemDto(String id, String name, String description, String imageUrl,
                          String condition, String category, LocalDateTime createdAt,
                          // Art
                          String artist, Integer artYear, String medium,
                          // Electronics
                          String brand, String electronicsModel, Integer warrantyMonths,
                          // Vehicle
                          String make, String vehicleModel, Integer vehicleYear, Integer mileage) {
        public static ItemDto of(Item i) {
            if (i == null) return null;
            String artist = null, medium = null;
            Integer artYear = null;
            String brand = null, eModel = null;
            Integer warranty = null;
            String make = null, vModel = null;
            Integer vYear = null, mileage = null;

            switch (i) {
                case Art a -> { artist = a.getArtist(); artYear = a.getYear(); medium = a.getMedium(); }
                case Electronics e -> { brand = e.getBrand(); eModel = e.getModel(); warranty = e.getWarrantyMonths(); }
                case Vehicle v -> { make = v.getMake(); vModel = v.getModel(); vYear = v.getYear(); mileage = v.getMileage(); }
                default -> { /* không cần */ }
            }
            return new ItemDto(i.getId(), i.getName(), i.getDescription(), i.getImageUrl(),
                    i.getCondition(), i.getCategory(), i.getCreatedAt(),
                    artist, artYear, medium,
                    brand, eModel, warranty,
                    make, vModel, vYear, mileage);
        }
    }

    public record BidDto(String transactionId, String bidderId, String bidderUsername,
                         double amount, boolean autoBid, String status, LocalDateTime timestamp) {
        public static BidDto of(BidTransaction b) {
            if (b == null) return null;
            String bId = b.getBidder() != null ? b.getBidder().getId() : null;
            String bUsr = b.getBidder() != null ? b.getBidder().getUsername() : null;
            return new BidDto(b.getTransactionId(), bId, bUsr, b.getAmount(),
                    b.isAutoBid(), b.getStatus(), b.getTimestamp());
        }
    }

    public record AuctionSummaryDto(String auctionId, String itemName, String category,
                                    String imageUrl,
                                    double currentPrice, AuctionStatus status,
                                    LocalDateTime startTime, LocalDateTime endTime,
                                    String sellerUsername,
                                    String currentLeaderUsername, int bidCount) {
        public static AuctionSummaryDto of(Auction a) {
            if (a == null) return null;
            String itemName = a.getItem() != null ? a.getItem().getName() : "(?)";
            String cat = a.getItem() != null ? a.getItem().getCategory() : "";
            String img = a.getItem() != null ? a.getItem().getImageUrl() : null;
            String seller = a.getSeller() != null ? a.getSeller().getUsername() : null;
            String leader = a.getCurrentLeader() != null ? a.getCurrentLeader().getUsername() : null;
            int count = a.getBids() == null ? 0 : a.getBids().size();
            return new AuctionSummaryDto(a.getAuctionId(), itemName, cat, img,
                    a.getCurrentPrice(), a.getStatus(), a.getStartTime(), a.getEndTime(),
                    seller, leader, count);
        }
    }

    public record AuctionDetailDto(String auctionId, ItemDto item, UserDto seller,
                                   double startPrice, double currentPrice, double reservePrice,
                                   AuctionStatus status, UserDto currentLeader,
                                   LocalDateTime startTime, LocalDateTime endTime,
                                   List<BidDto> bids) {
        public static AuctionDetailDto of(Auction a) {
            if (a == null) return null;
            List<BidDto> bids = new ArrayList<>();
            if (a.getBids() != null) {
                for (BidTransaction b : a.getBids()) bids.add(BidDto.of(b));
            }
            Seller s = a.getSeller();
            Bidder lead = a.getCurrentLeader();
            return new AuctionDetailDto(
                    a.getAuctionId(),
                    ItemDto.of(a.getItem()),
                    s != null ? UserDto.of(s) : null,
                    a.getStartPrice(), a.getCurrentPrice(), a.getReservePrice(),
                    a.getStatus(),
                    lead != null ? UserDto.of(lead) : null,
                    a.getStartTime(), a.getEndTime(),
                    bids
            );
        }
    }

    public record ErrorResponse(String code, String message) { }

    public record SuccessResponse(boolean success, String message) {
        public static SuccessResponse ok() { return new SuccessResponse(true, "OK"); }
        public static SuccessResponse ok(String msg) { return new SuccessResponse(true, msg); }
    }
}
