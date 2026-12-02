package com.eservices.web;

import com.eservices.model.Category;
import com.eservices.model.Feedback;
import com.eservices.model.Rating;
import com.eservices.model.ServiceItem;
import com.eservices.model.ServiceOrder;
import com.eservices.model.User;
import com.eservices.service.EServiceEngine;
import com.eservices.util.DBConnection;
import com.eservices.util.JsonUtil;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/**
 * Embedded HTTP Server exposing the E-Services REST API and serving the web/ frontend.
 */
public class EServicesServer {
    private static final String SESSION_COOKIE = "ESERVICES_SESSION";

    private final EServiceEngine engine;
    private final Map<String, User> sessions = new ConcurrentHashMap<>();
    private final Path webRoot = Paths.get("web").toAbsolutePath().normalize();
    private final int port;
    private volatile boolean dbInitialized;
    private HttpServer server;

    public EServicesServer() {
        this(new EServiceEngine(), DBConnection.getServerPort(), false);
    }

    public EServicesServer(EServiceEngine engine, int port) {
        this(engine, port, true);
    }

    private EServicesServer(EServiceEngine engine, int port, boolean preInitialized) {
        this.engine = engine;
        this.port = port;
        this.dbInitialized = preInitialized;
    }

    public static void main(String[] args) throws IOException {
        new EServicesServer().start();
    }

    public void start() throws IOException {
        if (!dbInitialized) {
            try {
                engine.refreshIndexes();
                dbInitialized = true;
                System.out.println("[OK] Connected to MySQL and loaded service indexes (Trie, HashIndex, MaxHeap).");
            } catch (SQLException e) {
                System.err.println("[WARN] Could not connect to MySQL at startup: " + e.getMessage());
                System.err.println("       Ensure MySQL is running and sql/schema.sql has been imported.");
            }
        }

        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(12));
        server.start();

        System.out.println("====================================================");
        System.out.println("  E-Services (KT_ES_005) Web Server Running");
        System.out.println("  URL: http://localhost:" + port);
        System.out.println("====================================================");
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void ensureDbReady() throws SQLException {
        if (!dbInitialized) {
            synchronized (this) {
                if (!dbInitialized) {
                    engine.refreshIndexes();
                    dbInitialized = true;
                }
            }
        }
    }

    private void handleApi(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod().toUpperCase();
        String path = ex.getRequestURI().getPath();
        Map<String, String> query = parseQuery(ex.getRequestURI().getRawQuery());

        try {
            if ("GET".equals(method) && "/api/health".equals(path)) {
                boolean dbOk = true;
                String dbMsg = "connected";
                try {
                    ensureDbReady();
                } catch (SQLException e) {
                    dbOk = false;
                    dbMsg = e.getMessage();
                }
                sendJson(ex, 200, Map.of("status", "ok", "dbConnected", dbOk, "dbMessage", dbMsg));
                return;
            }

            ensureDbReady();

            // Auth routes
            if ("POST".equals(method) && "/api/auth/register".equals(path)) {
                Map<String, String> body = readJsonBody(ex);
                User user = engine.register(
                        body.get("fullName"),
                        body.get("email"),
                        body.get("password"),
                        body.get("phone"),
                        body.get("location")
                );
                String token = createSession(ex, user);
                sendJson(ex, 201, Map.of("user", toUserMap(user), "token", token));
                return;
            }

            if ("POST".equals(method) && "/api/auth/login".equals(path)) {
                Map<String, String> body = readJsonBody(ex);
                User user = engine.login(body.get("email"), body.get("password"));
                if (user == null) {
                    sendError(ex, 401, "Invalid email or password.");
                    return;
                }
                String token = createSession(ex, user);
                sendJson(ex, 200, Map.of("user", toUserMap(user), "token", token));
                return;
            }

            if ("POST".equals(method) && "/api/auth/logout".equals(path)) {
                String token = extractToken(ex);
                if (token != null) {
                    sessions.remove(token);
                }
                ex.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=; Path=/; Max-Age=0; HttpOnly");
                sendJson(ex, 200, Map.of("message", "Logged out"));
                return;
            }

            if ("GET".equals(method) && "/api/auth/me".equals(path)) {
                User user = getCurrentUser(ex);
                if (user == null) {
                    sendJson(ex, 200, Map.of("authenticated", false));
                } else {
                    sendJson(ex, 200, Map.of("authenticated", true, "user", toUserMap(user)));
                }
                return;
            }

            // Categories
            if ("GET".equals(method) && "/api/categories".equals(path)) {
                List<Map<String, Object>> cats = new ArrayList<>();
                for (Category c : engine.getCategories()) {
                    cats.add(toCategoryMap(c));
                }
                sendJson(ex, 200, Map.of("categories", cats));
                return;
            }

            if ("POST".equals(method) && "/api/admin/categories".equals(path)) {
                if (requireAdmin(ex) == null) return;
                Map<String, String> body = readJsonBody(ex);
                Category created = engine.addCategory(body.get("name"), body.get("description"));
                sendJson(ex, 201, Map.of("category", toCategoryMap(created)));
                return;
            }

            // Services & Search
            if ("GET".equals(method) && "/api/services/autocomplete".equals(path)) {
                String q = query.getOrDefault("q", "");
                int limit = parseIntOrDefault(query.get("limit"), 8);
                List<Map<String, Object>> items = toServiceList(engine.autocomplete(q, limit));
                sendJson(ex, 200, Map.of("suggestions", items));
                return;
            }

            if ("GET".equals(method) && "/api/services/top-rated".equals(path)) {
                int limit = parseIntOrDefault(query.get("limit"), 6);
                String category = query.get("category");
                List<Map<String, Object>> items = toServiceList(engine.getTopRated(limit, category));
                sendJson(ex, 200, Map.of("services", items));
                return;
            }

            if ("GET".equals(method) && "/api/services".equals(path)) {
                String q = query.get("q");
                String category = query.get("category");
                String location = query.get("location");
                Double minCost = parseDoubleOrNull(query.get("minCost"));
                Double maxCost = parseDoubleOrNull(query.get("maxCost"));
                String qualityTier = query.get("qualityTier");
                List<ServiceItem> results = engine.searchServices(q, category, location, minCost, maxCost, qualityTier);
                sendJson(ex, 200, Map.of("services", toServiceList(results), "count", results.size()));
                return;
            }

            if ("GET".equals(method) && path.startsWith("/api/services/")) {
                int id = parsePathId(path, "/api/services/");
                ServiceItem item = engine.getServiceById(id);
                if (item == null) {
                    sendError(ex, 404, "Service not found.");
                    return;
                }
                List<Map<String, Object>> feedbacks = toFeedbackList(engine.getFeedbacks(id));
                List<Map<String, Object>> ratings = toRatingList(engine.getRatings(id));
                sendJson(ex, 200, Map.of(
                        "service", toServiceMap(item),
                        "feedbacks", feedbacks,
                        "ratings", ratings
                ));
                return;
            }

            // Admin Service CRUD
            if ("POST".equals(method) && "/api/admin/services".equals(path)) {
                if (requireAdmin(ex) == null) return;
                Map<String, String> body = readJsonBody(ex);
                ServiceItem item = parseServiceBody(body);
                ServiceItem created = engine.addService(item);
                sendJson(ex, 201, Map.of("service", toServiceMap(created)));
                return;
            }

            if ("PUT".equals(method) && path.startsWith("/api/admin/services/")) {
                if (requireAdmin(ex) == null) return;
                int id = parsePathId(path, "/api/admin/services/");
                Map<String, String> body = readJsonBody(ex);
                ServiceItem item = parseServiceBody(body);
                item.setId(id);
                ServiceItem updated = engine.updateService(item);
                sendJson(ex, 200, Map.of("service", toServiceMap(updated)));
                return;
            }

            if ("DELETE".equals(method) && path.startsWith("/api/admin/services/")) {
                if (requireAdmin(ex) == null) return;
                int id = parsePathId(path, "/api/admin/services/");
                boolean deleted = engine.deleteService(id);
                if (!deleted) {
                    sendError(ex, 404, "Service not found.");
                    return;
                }
                sendJson(ex, 200, Map.of("deleted", true));
                return;
            }

            // Orders
            if ("POST".equals(method) && "/api/orders".equals(path)) {
                User user = requireAuth(ex);
                if (user == null) return;
                Map<String, String> body = readJsonBody(ex);
                int serviceId = parseIntOrDefault(body.get("serviceId"), -1);
                String rawType = body.get("orderType");
                String typeStr = (rawType != null && !rawType.isBlank()) ? rawType.trim().toUpperCase() : "ORDER";
                ServiceOrder.OrderType orderType = ServiceOrder.OrderType.valueOf(typeStr);
                ServiceOrder created = engine.placeOrder(user.getId(), serviceId, orderType, body.get("notes"));
                sendJson(ex, 201, Map.of("order", toOrderMap(created)));
                return;
            }

            if ("GET".equals(method) && "/api/orders/my".equals(path)) {
                User user = requireAuth(ex);
                if (user == null) return;
                sendJson(ex, 200, Map.of("orders", toOrderList(engine.getUserOrders(user.getId()))));
                return;
            }

            if ("GET".equals(method) && "/api/admin/orders".equals(path)) {
                if (requireAdmin(ex) == null) return;
                sendJson(ex, 200, Map.of("orders", toOrderList(engine.getAllOrders())));
                return;
            }

            if ("PUT".equals(method) && path.startsWith("/api/admin/orders/")) {
                if (requireAdmin(ex) == null) return;
                int orderId = parsePathId(path, "/api/admin/orders/");
                Map<String, String> body = readJsonBody(ex);
                String rawStatus = body.get("status");
                ServiceOrder.Status status = ServiceOrder.Status.valueOf(rawStatus != null ? rawStatus.trim().toUpperCase() : "");
                boolean updated = engine.updateOrderStatus(orderId, status);
                if (!updated) {
                    sendError(ex, 404, "Order not found.");
                    return;
                }
                sendJson(ex, 200, Map.of("updated", true, "status", status.name()));
                return;
            }

            // Feedback
            if ("POST".equals(method) && "/api/feedback".equals(path)) {
                User user = requireAuth(ex);
                if (user == null) return;
                Map<String, String> body = readJsonBody(ex);
                int serviceId = parseIntOrDefault(body.get("serviceId"), -1);
                Feedback created = engine.addFeedback(user.getId(), serviceId, body.get("comment"));
                sendJson(ex, 201, Map.of("feedback", toFeedbackMap(created)));
                return;
            }

            if ("GET".equals(method) && "/api/feedback".equals(path)) {
                int serviceId = parseIntOrDefault(query.get("serviceId"), -1);
                if (serviceId <= 0) {
                    sendError(ex, 400, "Valid serviceId query parameter is required.");
                    return;
                }
                sendJson(ex, 200, Map.of("feedbacks", toFeedbackList(engine.getFeedbacks(serviceId))));
                return;
            }

            // Ratings
            if ("POST".equals(method) && "/api/ratings".equals(path)) {
                User user = requireAuth(ex);
                if (user == null) return;
                Map<String, String> body = readJsonBody(ex);
                int serviceId = parseIntOrDefault(body.get("serviceId"), -1);
                int score = parseIntOrDefault(body.get("score"), 0);
                engine.addOrUpdateRating(user.getId(), serviceId, score, body.get("review"));
                ServiceItem updated = engine.getServiceById(serviceId);
                sendJson(ex, 200, Map.of(
                        "message", "Rating saved",
                        "service", updated != null ? toServiceMap(updated) : Map.of()
                ));
                return;
            }

            if ("GET".equals(method) && "/api/ratings".equals(path)) {
                int serviceId = parseIntOrDefault(query.get("serviceId"), -1);
                if (serviceId <= 0) {
                    sendError(ex, 400, "Valid serviceId query parameter is required.");
                    return;
                }
                sendJson(ex, 200, Map.of("ratings", toRatingList(engine.getRatings(serviceId))));
                return;
            }

            // Recent Activity
            if ("GET".equals(method) && "/api/activity".equals(path)) {
                sendJson(ex, 200, Map.of("activities", engine.getRecentActivity()));
                return;
            }

            sendError(ex, 404, "API endpoint not found: " + method + " " + path);
        } catch (IllegalArgumentException e) {
            sendError(ex, 400, e.getMessage());
        } catch (SQLException e) {
            sendError(ex, 503, "Database error: " + e.getMessage());
        } catch (Exception e) {
            sendError(ex, 500, "Internal server error: " + e.getMessage());
        }
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method not allowed");
            return;
        }
        String reqPath = ex.getRequestURI().getPath();
        if (reqPath == null || "/".equals(reqPath) || reqPath.isBlank()) {
            reqPath = "/index.html";
        }
        String relative = reqPath.startsWith("/") ? reqPath.substring(1) : reqPath;
        Path target = webRoot.resolve(relative).normalize();

        if (!target.startsWith(webRoot) || !Files.exists(target) || Files.isDirectory(target)) {
            target = webRoot.resolve("index.html");
            if (!Files.exists(target)) {
                sendText(ex, 404, "text/plain", "404 Not Found");
                return;
            }
        }

        byte[] bytes = Files.readAllBytes(target);
        String contentType = guessContentType(target.toString());
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    // --- Session & Auth Helpers ---

    private String createSession(HttpExchange ex, User user) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, user);
        ex.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Lax");
        return token;
    }

    private User getCurrentUser(HttpExchange ex) {
        String token = extractToken(ex);
        return token != null ? sessions.get(token) : null;
    }

    private User requireAuth(HttpExchange ex) throws IOException {
        User user = getCurrentUser(ex);
        if (user == null) {
            sendError(ex, 401, "Authentication required. Please sign in.");
            return null;
        }
        return user;
    }

    private User requireAdmin(HttpExchange ex) throws IOException {
        User user = requireAuth(ex);
        if (user == null) return null;
        if (user.getRole() != User.Role.ADMIN) {
            sendError(ex, 403, "Administrator privileges required.");
            return null;
        }
        return user;
    }

    private String extractToken(HttpExchange ex) {
        Headers headers = ex.getRequestHeaders();
        String headerToken = headers.getFirst("X-Session-Token");
        if (headerToken != null && !headerToken.isBlank()) {
            return headerToken.trim();
        }
        List<String> cookies = headers.get("Cookie");
        if (cookies != null) {
            for (String cookieHeader : cookies) {
                for (String part : cookieHeader.split(";")) {
                    String trimmed = part.trim();
                    if (trimmed.startsWith(SESSION_COOKIE + "=")) {
                        return trimmed.substring((SESSION_COOKIE + "=").length()).trim();
                    }
                }
            }
        }
        return null;
    }

    // --- JSON / Request Helpers ---

    private Map<String, String> readJsonBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            String raw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return JsonUtil.parseObject(raw);
        }
    }

    private ServiceItem parseServiceBody(Map<String, String> body) {
        ServiceItem item = new ServiceItem();
        item.setCategoryId(parseIntOrDefault(body.get("categoryId"), 0));
        item.setTitle(body.get("title"));
        item.setDescription(body.get("description"));
        item.setProviderName(body.get("providerName"));
        item.setProviderContact(body.get("providerContact"));
        Double cost = parseDoubleOrNull(body.get("cost"));
        item.setCost(cost != null ? cost : -1);
        String rawTier = body.get("qualityTier");
        String tierStr = (rawTier != null && !rawTier.isBlank()) ? rawTier.trim().toUpperCase() : "STANDARD";
        item.setQualityTier(ServiceItem.QualityTier.valueOf(tierStr));
        item.setLocation(body.get("location"));
        return item;
    }

    private void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = JsonUtil.toJson(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, Map.of("error", message != null ? message : "Error"));
    }

    private void sendText(HttpExchange ex, int status, String contentType, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", contentType + "; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    // --- DTO Mappers ---

    private Map<String, Object> toUserMap(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("fullName", u.getFullName());
        m.put("email", u.getEmail());
        m.put("phone", u.getPhone());
        m.put("location", u.getLocation());
        m.put("role", u.getRole().name());
        return m;
    }

    private Map<String, Object> toCategoryMap(Category c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("description", c.getDescription());
        return m;
    }

    private List<Map<String, Object>> toServiceList(List<ServiceItem> items) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (ServiceItem item : items) {
            list.add(toServiceMap(item));
        }
        return list;
    }

    private Map<String, Object> toServiceMap(ServiceItem s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("categoryId", s.getCategoryId());
        m.put("categoryName", s.getCategoryName());
        m.put("title", s.getTitle());
        m.put("description", s.getDescription());
        m.put("providerName", s.getProviderName());
        m.put("providerContact", s.getProviderContact());
        m.put("cost", s.getCost());
        m.put("qualityTier", s.getQualityTier() != null ? s.getQualityTier().name() : "STANDARD");
        m.put("location", s.getLocation());
        m.put("avgRating", s.getAvgRating());
        m.put("ratingCount", s.getRatingCount());
        return m;
    }

    private List<Map<String, Object>> toOrderList(List<ServiceOrder> orders) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (ServiceOrder o : orders) {
            list.add(toOrderMap(o));
        }
        return list;
    }

    private Map<String, Object> toOrderMap(ServiceOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("userId", o.getUserId());
        m.put("userName", o.getUserName());
        m.put("serviceId", o.getServiceId());
        m.put("serviceTitle", o.getServiceTitle());
        m.put("providerName", o.getProviderName());
        m.put("providerContact", o.getProviderContact());
        m.put("orderType", o.getOrderType() != null ? o.getOrderType().name() : "ORDER");
        m.put("notes", o.getNotes());
        m.put("status", o.getStatus() != null ? o.getStatus().name() : "PENDING");
        m.put("createdAt", o.getCreatedAt() != null ? o.getCreatedAt().toString() : "");
        return m;
    }

    private List<Map<String, Object>> toFeedbackList(List<Feedback> feedbacks) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Feedback f : feedbacks) {
            list.add(toFeedbackMap(f));
        }
        return list;
    }

    private Map<String, Object> toFeedbackMap(Feedback f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", f.getId());
        m.put("userId", f.getUserId());
        m.put("userName", f.getUserName());
        m.put("serviceId", f.getServiceId());
        m.put("serviceTitle", f.getServiceTitle());
        m.put("comment", f.getComment());
        m.put("createdAt", f.getCreatedAt() != null ? f.getCreatedAt().toString() : "");
        return m;
    }

    private List<Map<String, Object>> toRatingList(List<Rating> ratings) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Rating r : ratings) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("userId", r.getUserId());
            m.put("userName", r.getUserName());
            m.put("serviceId", r.getServiceId());
            m.put("serviceTitle", r.getServiceTitle());
            m.put("providerName", r.getProviderName());
            m.put("score", r.getScore());
            m.put("review", r.getReview());
            m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
            list.add(m);
        }
        return list;
    }

    // --- Parsing Utilities ---

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> map = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return map;
        for (String pair : rawQuery.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static int parsePathId(String path, String prefix) {
        String tail = path.substring(prefix.length()).replaceAll("/+$", "");
        try {
            return Integer.parseInt(tail);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid numeric ID in path: " + tail);
        }
    }

    private static int parseIntOrDefault(String val, int def) {
        if (val == null || val.isBlank()) return def;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static Double parseDoubleOrNull(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid numeric value: " + val);
        }
    }

    private static String guessContentType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".html")) return "text/html; charset=UTF-8";
        if (lower.endsWith(".css")) return "text/css; charset=UTF-8";
        if (lower.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (lower.endsWith(".json")) return "application/json; charset=UTF-8";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }
}
