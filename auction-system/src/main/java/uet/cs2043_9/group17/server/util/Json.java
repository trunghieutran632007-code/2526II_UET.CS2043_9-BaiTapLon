package uet.cs2043_9.group17.server.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Wrapper Gson dùng chung cho cả server (REST encode/decode) và client (ApiClient).
 * <p>
 * Cấu hình:
 * <ul>
 *   <li>{@link LocalDateTime} ↔ ISO-8601 string</li>
 *   <li>Không serialize null field (cho JSON gọn)</li>
 * </ul>
 * </p>
 */
public final class Json {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private static final TypeAdapter<LocalDateTime> LDT_ADAPTER = new TypeAdapter<>() {
        @Override
        public void write(JsonWriter out, LocalDateTime value) throws IOException {
            if (value == null) out.nullValue();
            else out.value(ISO.format(value));
        }

        @Override
        public LocalDateTime read(JsonReader in) throws IOException {
            if (in.peek() == com.google.gson.stream.JsonToken.NULL) {
                in.nextNull();
                return null;
            }
            return LocalDateTime.parse(in.nextString(), ISO);
        }
    };

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class, LDT_ADAPTER)
            .serializeNulls()      // giữ null để client biết field nào null
            .create();

    private Json() { }

    public static String stringify(Object value) {
        return GSON.toJson(value);
    }

    public static <T> T parse(String json, Class<T> type) {
        return GSON.fromJson(json, type);
    }

    public static Gson gson() {
        return GSON;
    }
}
