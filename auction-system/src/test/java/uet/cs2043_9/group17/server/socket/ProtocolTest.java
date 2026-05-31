package uet.cs2043_9.group17.server.socket;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests cho {@link Protocol} — encode, parse, escape, unescape.
 * Đảm bảo wire format ổn định khi protocol được tiến hóa.
 */
class ProtocolTest {

    @Test
    @DisplayName("encode + parse khứ hồi: type + 3 field hợp lệ")
    void encodeParse_roundTrip() {
        String wire = Protocol.encode(Protocol.BID_UPDATE, "AUC-1", 1_500_000L, "user-42");
        assertEquals("BID_UPDATE|AUC-1|1500000|user-42", wire);

        Protocol.Message m = Protocol.parse(wire);
        assertNotNull(m);
        assertEquals(Protocol.BID_UPDATE, m.type());
        assertEquals("AUC-1", m.field(0));
        assertEquals("1500000", m.field(1));
        assertEquals("user-42", m.field(2));
    }

    @Test
    @DisplayName("parse: line rỗng/null → null")
    void parse_empty_returnsNull() {
        assertNull(Protocol.parse(null));
        assertNull(Protocol.parse(""));
        assertNull(Protocol.parse("   "));
    }

    @Test
    @DisplayName("parse: message không có field → fields rỗng")
    void parse_noFields_emptyFieldList() {
        Protocol.Message m = Protocol.parse("PING");
        assertNotNull(m);
        assertEquals(Protocol.PING, m.type());
        assertTrue(m.fields().isEmpty());
        assertNull(m.field(0));
    }

    @Test
    @DisplayName("escape/unescape: ký tự '|' và xuống dòng bị mã hóa và khôi phục đúng")
    void escapeUnescape_specialChars() {
        String raw = "hello|world\nnewline";
        String escaped = Protocol.escape(raw);
        assertFalse(escaped.contains("|"));
        assertFalse(escaped.contains("\n"));
        assertEquals(raw, Protocol.unescape(escaped));
    }

    @Test
    @DisplayName("encode: null field → chuỗi rỗng giữ chỗ")
    void encode_nullField_becomesEmpty() {
        String wire = Protocol.encode(Protocol.OUTBID_NOTICE, null, 5000);
        assertEquals("OUTBID_NOTICE||5000", wire);

        Protocol.Message m = Protocol.parse(wire);
        assertNotNull(m);
        assertEquals(Protocol.OUTBID_NOTICE, m.type());
        assertEquals("", m.field(0));
        assertEquals("5000", m.field(1));
    }

    @Test
    @DisplayName("BID_UPDATE wire format: gồm 7 field (incl. autoBid)")
    void bidUpdate_wireFormat_hasAutoBidField() {
        String wire = Protocol.encode(Protocol.BID_UPDATE,
                "AUC-X", 1_500_000L, "u1", "alice", 3, "2026-05-14T10:00:00", "1");
        Protocol.Message m = Protocol.parse(wire);
        assertNotNull(m);
        assertEquals(7, m.fields().size());
        assertEquals("1", m.field(6), "Field cuối phải là cờ autoBid");
    }
}
