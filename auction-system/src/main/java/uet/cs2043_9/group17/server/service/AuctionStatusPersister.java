package uet.cs2043_9.group17.server.service;

import uet.cs2043_9.group17.model.entity.Auction;
import uet.cs2043_9.group17.model.entity.AuctionStatus;
import uet.cs2043_9.group17.observer.Observer;
import uet.cs2043_9.group17.server.dao.AuctionDAO;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Observer ghi trạng thái phiên xuống DB mỗi khi trạng thái thay đổi.
 * <p>
 * Trước đây chỉ các endpoint close/cancel thủ công mới gọi
 * {@link AuctionDAO#updateStatus}; còn các lần chuyển trạng thái do scheduler của
 * {@link Auction} tự thực hiện (OPEN → RUNNING khi tới giờ, RUNNING →
 * FINISHED/CANCELED khi hết giờ) chỉ đổi trong RAM. Hệ quả: danh sách phiên (đọc
 * thẳng DB) hiển thị phiên đã kết thúc là RUNNING, và sau khi restart server phiên
 * bị kẹt ở RUNNING mãi — không có người thắng, không thanh toán được.
 * </p>
 * <p>
 * Chỉ ghi khi trạng thái thực sự khác lần ghi trước (bid mới, gia hạn giờ... cũng
 * gọi {@code notifyObservers} nhưng không đổi trạng thái). Callback chạy đồng bộ
 * trong lock của phiên nên các lần ghi luôn đúng thứ tự chuyển trạng thái; việc
 * chuyển trạng thái chỉ xảy ra vài lần mỗi phiên nên chi phí ghi DB trong lock là
 * chấp nhận được.
 * </p>
 */
public class AuctionStatusPersister implements Observer {

    private static final Logger LOG = Logger.getLogger(AuctionStatusPersister.class.getName());

    private final AuctionDAO auctionDAO;

    /** Trạng thái đã ghi thành công gần nhất của từng phiên. */
    private final Map<String, AuctionStatus> lastWritten = new ConcurrentHashMap<>();

    /**
     * @param auctionDAO DAO dùng để ghi cột {@code status} của bảng {@code auctions}
     */
    public AuctionStatusPersister(AuctionDAO auctionDAO) {
        this.auctionDAO = auctionDAO;
    }

    @Override
    public void update(Auction a) {
        if (a == null || a.getAuctionId() == null) return;
        String aid = a.getAuctionId();
        AuctionStatus status = a.getStatus();
        if (lastWritten.get(aid) == status) return;

        if (auctionDAO.updateStatus(aid, status)) {
            lastWritten.put(aid, status);
        } else {
            LOG.log(Level.WARNING, "Không ghi được trạng thái {0} của phiên {1}",
                    new Object[]{status, aid});
        }
    }
}
