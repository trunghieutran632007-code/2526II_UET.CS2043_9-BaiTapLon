package uet.cs2043_9.group17.server.socket;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Định nghĩa giao thức TCP socket giữa server và client.
 * <p>
 * Format mỗi dòng: {@code TYPE|FIELD1|FIELD2|...|FIELDn}.
 * Field cấm chứa ký tự {@code '|'} hoặc {@code '\n'} — nếu cần, gọi
 * {@link #escape(String)} trước khi encode và {@link #unescape(String)} sau khi parse.
 * </p>
 * <p>
 * Toàn bộ message type được khai báo dưới dạng hằng số để IDE auto-complete
 * và tránh sai chính tả khi compare. Xem đặc tả chi tiết ở
 * {@code docs/protocol.md}.
 * </p>
 */
public final class Protocol {

    // ===== Client → Server =====
    public static final String HELLO       = "HELLO";
    public static final String SUBSCRIBE   = "SUBSCRIBE";
    public static final String UNSUBSCRIBE = "UNSUBSCRIBE";
    public static final String PING        = "PING";

    // ===== Server → Client =====
    public static final String WELCOME        = "WELCOME";
    public static final String PONG           = "PONG";
    public static final String BID_UPDATE     = "BID_UPDATE";
    public static final String TIME_EXTENDED  = "TIME_EXTENDED";
    public static final String AUCTION_CLOSED = "AUCTION_CLOSED";
    public static final String OUTBID_NOTICE  = "OUTBID_NOTICE";
    public static final String ERROR          = "ERROR";

    // ===== Error codes =====
    public static final String ERR_AUTH_FAILED = "AUTH_FAILED";
    public static final String ERR_MALFORMED   = "MALFORMED";
    public static final String ERR_NOT_HELLO   = "NOT_HELLO";

    /** Cấm khởi tạo — class chỉ chứa hằng số và static helper. */
    private Protocol() { }

    /**
     * Một message đã được parse: gồm type và danh sách field (có thể rỗng).
     *
     * @param type   loại message (vd {@link #BID_UPDATE}, {@link #SUBSCRIBE}…) — tương ứng phần đầu tiên trước dấu {@code |}
     * @param fields danh sách field đi kèm sau {@code type}, đã được {@link #unescape} sẵn; có thể rỗng nếu message không có payload
     */
    public record Message(String type, List<String> fields) {
        /** Lấy field theo chỉ số, trả về {@code null} nếu không đủ. */
        public String field(int i) {
            return (i >= 0 && i < fields.size()) ? fields.get(i) : null;
        }
    }

    /**
     * Parse một dòng raw thành {@link Message}.
     *
     * @param line dòng đọc từ socket (đã loại bỏ {@code \n})
     * @return {@link Message} hoặc {@code null} nếu rỗng/invalid
     */
    public static Message parse(String line) {
        if (line == null) return null;
        String trimmed = line.strip();
        if (trimmed.isEmpty()) return null;

        // -1 để giữ lại các field rỗng ở cuối (split mặc định bỏ trailing empty)
        String[] parts = trimmed.split("\\|", -1); //Không bỏ field rỗng ở cuối
        String type = parts[0];
        List<String> fields = new ArrayList<>(parts.length - 1);
        for (int i = 1; i < parts.length; i++) {
            fields.add(unescape(parts[i]));
        }
        return new Message(type, fields);
    }

    /**
     * Encode message ra dòng để gửi qua socket.
     * <p>
     * Mỗi {@code field} sẽ được {@link #escape(String)}; {@code null} → chuỗi rỗng.
     * </p>
     *
     * @param type   message type (xem các hằng số trong class này)
     * @param fields các field (số, chuỗi, enum… đều được — sẽ gọi {@code toString})
     * @return chuỗi đã encode, KHÔNG kèm {@code \n} cuối (caller tự thêm hoặc dùng {@code println})
     */
    public static String encode(String type, Object... fields) {
        StringBuilder sb = new StringBuilder(type);
        for (Object f : fields) {
            sb.append('|');
            sb.append(escape(f == null ? "" : f.toString()));
        }
        return sb.toString();
    }

    /** Thay {@code |} → {@code %7C} và {@code \n} → {@code %0A} để an toàn khi truyền. */
    public static String escape(String s) {
        if (s == null) return "";
        return s.replace("|", "%7C").replace("\n", "%0A").replace("\r", "%0D");
    }

    /** Đảo ngược {@link #escape(String)}. */
    public static String unescape(String s) {
        if (s == null) return null;
        return s.replace("%0D", "\r").replace("%0A", "\n").replace("%7C", "|");
    }

    /**
     * Tiện ích: ghép các phần lại để in lỗi debug.
     */
    static String summary(String type, Object... fields) {
        return type + Arrays.toString(fields);
    }
}
