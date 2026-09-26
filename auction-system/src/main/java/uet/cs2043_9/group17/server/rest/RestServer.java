package uet.cs2043_9.group17.server.rest;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import uet.cs2043_9.group17.server.util.Dto;
import uet.cs2043_9.group17.server.util.Json;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wrapper mỏng quanh {@link HttpServer} built-in để có DSL routing đơn giản.
 * <p>
 * Hỗ trợ pattern URL kiểu Express ({@code /auctions/{id}/bids}). Mỗi handler
 * nhận {@link Ctx} chứa method, path params, query string, body — đủ cho
 * use case CRUD của dự án.
 * </p>
 * <p>
 * Routing không dùng Map theo path chính xác (vì có path param), mà duyệt
 * danh sách route theo thứ tự đăng ký. Vì số route ít (~10) nên hiệu năng OK.
 * </p>
 */
public class RestServer {

    public static final int DEFAULT_PORT = 7070;

    /**
     * Định nghĩa một route đã đăng ký.
     *
     * @param method     HTTP method (vd {@code "GET"}, {@code "POST"}) — phân biệt route cùng path khác verb
     * @param regex      regex compile sẵn từ pattern path, dùng {@code matcher.matches()} ở mỗi request
     * @param paramNames danh sách tên placeholder theo thứ tự xuất hiện trong pattern (vd {@code ["id"]} cho {@code /auctions/{id}})
     * @param handler    function pointer xử lý request khi pattern khớp
     */
    private record Route(String method, Pattern regex, java.util.List<String> paramNames, Handler handler) { }

    /** Function pointer của handler. */
    @FunctionalInterface
    public interface Handler {
        void handle(Ctx ctx) throws IOException;
    }

    /** Context truyền vào handler.
     *
     * */
    public static class Ctx {
        public final HttpExchange exchange;
        public final Map<String, String> pathParams;
        public final Map<String, String> queryParams;
        public final String method;
        public final String path;

        Ctx(HttpExchange ex, Map<String, String> path, Map<String, String> query) {
            this.exchange = ex;
            this.pathParams = path;
            this.queryParams = query;
            this.method = ex.getRequestMethod();
            this.path = ex.getRequestURI().getPath();
        }

        public String pathParam(String name) { return pathParams.get(name); }

        public String queryParam(String name) { return queryParams.get(name); }

        public String header(String name) {
            return exchange.getRequestHeaders().getFirst(name);
        }

        public String body() throws IOException {
            try (InputStream is = exchange.getRequestBody()) {
                return new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        public <T> T bodyAs(Class<T> type) throws IOException { //parse JSON body -> record (obj)
            String b = body();
            if (b.isBlank()) return null;
            return Json.parse(b, type);
        }

        public void json(int status, Object value) throws IOException {
            byte[] bytes = Json.stringify(value).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(status, bytes.length);
            try (var os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }

        public void error(int status, String code, String message) throws IOException {
            json(status, new Dto.ErrorResponse(code, message));
        }

        public void notFound(String message) throws IOException {
            error(404, "NOT_FOUND", message);
        }

        public void badRequest(String message) throws IOException {
            error(400, "BAD_REQUEST", message);
        }

        public void unauthorized(String message) throws IOException {
            error(401, "UNAUTHORIZED", message);
        }

        public void forbidden(String message) throws IOException {
            error(403, "FORBIDDEN", message);
        }

        public void serverError(String message) throws IOException {
            error(500, "SERVER_ERROR", message);
        }
    }

    private final int port;
    private final java.util.List<Route> routes = new java.util.ArrayList<>();
    private HttpServer http;

    /**
     * Khởi tạo server (chưa start).
     *
     * @param port cổng cần lắng nghe (vd {@link #DEFAULT_PORT})
     */
    public RestServer(int port) {
        this.port = port;
    }

    /** Đăng ký route. {@code pattern} có thể chứa {@code {param}}.
     * Biên dịch pattern thành regex ngay lúc đăng ký
     * */
    public RestServer route(String method, String pattern, Handler handler) {
        StringBuilder regex = new StringBuilder("^");
        java.util.List<String> params = new java.util.ArrayList<>();
        for (String part : pattern.split("/")) {
            if (part.isEmpty()) continue;
            regex.append("/");
            if (part.startsWith("{") && part.endsWith("}")) {
                params.add(part.substring(1, part.length() - 1));
                regex.append("([^/]+)");
            } else {
                regex.append(Pattern.quote(part));
            }
        }
        regex.append("/?$");
        routes.add(new Route(method.toUpperCase(), Pattern.compile(regex.toString()), params, handler));
        return this;
    }

    /** Shortcut đăng ký route GET — tương đương {@code route("GET", p, h)}. */
    public RestServer get(String p, Handler h)    { return route("GET", p, h); }
    /** Shortcut đăng ký route POST — tương đương {@code route("POST", p, h)}. */
    public RestServer post(String p, Handler h)   { return route("POST", p, h); }
    /** Shortcut đăng ký route PUT — tương đương {@code route("PUT", p, h)}. */
    public RestServer put(String p, Handler h)    { return route("PUT", p, h); }
    /** Shortcut đăng ký route DELETE — tương đương {@code route("DELETE", p, h)}. */
    public RestServer delete(String p, Handler h) { return route("DELETE", p, h); }

    /**
     * Bind cổng và bắt đầu nhận request.
     * <p>
     * Dùng {@link HttpServer} built-in (com.sun.net) thay vì các framework
     * nặng (Spring, Spark, ...) — đủ cho quy mô bài tập và tránh dep cồng kềnh.
     * Mỗi request được xử lý bởi 1 trong 8 thread của pool, dispatch dựa trên
     * danh sách {@link #routes} đã đăng ký.
     * </p>
     *
     * @throws IOException nếu không bind được port (đã có process khác chiếm)
     */
    public void start() throws IOException {
        this.http = HttpServer.create(new InetSocketAddress(port), 0);
        http.createContext("/", this::dispatch);
        http.setExecutor(Executors.newFixedThreadPool(8, r -> {
            Thread t = new Thread(r, "rest-worker");
            t.setDaemon(true);
            return t;
        }));
        http.start();
        System.out.println("[RestServer] Listening on :" + port);
    }

    /**
     * Dừng server, cho phép các request đang xử lý tối đa 1 giây để kết thúc.
     * <p>
     * Được gọi từ shutdown hook trong {@code ServerMain}. Sau khi gọi, mọi
     * request mới sẽ bị từ chối ở tầng OS (connection refused).
     * </p>
     */
    public void shutdown() {
        if (http != null) http.stop(1);
        System.out.println("[RestServer] Stopped");
    }

    /**
     * Cổng thực sự đang lắng nghe. Khác {@code port} truyền vào constructor khi
     * khởi tạo với port {@code 0} (hệ điều hành tự chọn cổng trống) — cách test
     * dùng để chạy server thật mà không đụng cổng 7070.
     *
     * @return cổng đã bind sau {@link #start()}; trước đó trả về cổng cấu hình
     */
    public int boundPort() {
        return http != null ? http.getAddress().getPort() : port;
    }

    private void dispatch(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();

        for (Route r : routes) {
            if (!r.method().equals(method)) continue;
            Matcher m = r.regex().matcher(path);
            if (m.matches()) {
                Map<String, String> pathParams = new HashMap<>();
                for (int i = 0; i < r.paramNames().size(); i++) {
                    pathParams.put(r.paramNames().get(i), java.net.URLDecoder.decode(m.group(i + 1), StandardCharsets.UTF_8));
                }
                Map<String, String> query = parseQuery(ex.getRequestURI().getRawQuery());
                Ctx ctx = new Ctx(ex, pathParams, query);
                try {
                    r.handler().handle(ctx);
                } catch (Exception e) {
                    e.printStackTrace();
                    try { ctx.serverError(e.getMessage()); } catch (IOException ignored) { }
                }
                return;
            }
        }

        // 404
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        byte[] body = Json.stringify(new Dto.ErrorResponse("NOT_FOUND", method + " " + path))
                .getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(404, body.length);
        try (var os = ex.getResponseBody()) { os.write(body); }
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> out = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) return out;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) {
                out.put(java.net.URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
            } else {
                out.put(
                        java.net.URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                        java.net.URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8)
                );
            }
        }
        return out;
    }
}
