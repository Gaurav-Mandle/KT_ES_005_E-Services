package com.eservices;

import com.eservices.dao.CategoryDAO;
import com.eservices.dao.FeedbackDAO;
import com.eservices.dao.OrderDAO;
import com.eservices.dao.RatingDAO;
import com.eservices.dao.ServiceDAO;
import com.eservices.dao.UserDAO;
import com.eservices.datastructures.CategoryHashIndex;
import com.eservices.datastructures.RecentActivityLinkedList;
import com.eservices.datastructures.ServiceTrie;
import com.eservices.datastructures.TopRatedPriorityQueue;
import com.eservices.model.Category;
import com.eservices.model.Feedback;
import com.eservices.model.Rating;
import com.eservices.model.ServiceItem;
import com.eservices.model.ServiceOrder;
import com.eservices.model.User;
import com.eservices.service.EServiceEngine;
import com.eservices.util.JsonUtil;
import com.eservices.util.PasswordUtil;
import com.eservices.web.EServicesServer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TestRunner {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        testPasswordUtil();
        testJsonUtil();
        testServiceTrie();
        testCategoryHashIndex();
        testTopRatedPriorityQueue();
        testRecentActivityLinkedList();
        testEngineWithInMemoryDAOs();
        testHttpServerStaticAndHealth();
        testHttpApiEndToEnd();

        System.out.println("\n========================================");
        System.out.printf("Tests Passed: %d | Tests Failed: %d%n", passed, failed);
        System.out.println("========================================");
        if (failed > 0) {
            System.exit(1);
        }
        System.exit(0);
    }

    private static void assertTrue(String name, boolean cond) {
        if (cond) {
            passed++;
        } else {
            failed++;
            System.err.println("[FAIL] " + name);
        }
    }

    private static void assertEquals(String name, Object expected, Object actual) {
        if ((expected == null && actual == null) || (expected != null && expected.equals(actual))) {
            passed++;
        } else {
            failed++;
            System.err.println("[FAIL] " + name + " -> expected: " + expected + ", actual: " + actual);
        }
    }

    private static List<ServiceItem> sampleServices() {
        return List.of(
                new ServiceItem(1, 1, "Electrical", "Home Wiring & MCB Setup", "Rewiring", "VoltCare", "9001", 2500.0, ServiceItem.QualityTier.PREMIUM, "Bengaluru", 4.8, 12),
                new ServiceItem(2, 1, "Electrical", "Ceiling Fan Fitting", "Fan install", "SparkFix", "9002", 450.0, ServiceItem.QualityTier.BASIC, "Mumbai", 4.2, 5),
                new ServiceItem(3, 2, "Electronics", "Split AC Deep Cleaning", "AC service", "CoolTech", "9003", 1499.0, ServiceItem.QualityTier.STANDARD, "Bengaluru", 4.8, 20),
                new ServiceItem(4, 6, "Software", "Home Wi-Fi Mesh Setup", "Router config", "NetPulse", "9004", 1100.0, ServiceItem.QualityTier.STANDARD, "Bengaluru", 4.0, 2)
        );
    }

    private static void testPasswordUtil() {
        assertEquals("SHA-256 admin123 matches seed", "240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9", PasswordUtil.sha256("admin123"));
        assertEquals("SHA-256 user123 matches seed", "e606e38b0d8c19b24cf0ee3808183162ea7cd63ff7912dbb22b5e803286b4446", PasswordUtil.sha256("user123"));
        assertEquals("SHA-256 null", "", PasswordUtil.sha256(null));
    }

    private static void testJsonUtil() {
        Map<String, Object> obj = new LinkedHashMap<>();
        obj.put("name", "Volt\"Care\nLtd");
        obj.put("cost", 2500.5);
        obj.put("ok", true);
        obj.put("tags", List.of("Electrical", ServiceItem.QualityTier.PREMIUM));
        String json = JsonUtil.toJson(obj);
        assertTrue("JsonUtil escapes quote and newline", json.contains("\\\"Care\\nLtd"));
        assertTrue("JsonUtil serializes array", json.contains("[\"Electrical\",\"PREMIUM\"]"));

        Map<String, String> parsed = JsonUtil.parseObject("{\"email\":\"a@b.com\",\"score\":5,\"active\":true,\"note\":null,\"q\":\"hi \\\"there\\\"\"}");
        assertEquals("parseObject email", "a@b.com", parsed.get("email"));
        assertEquals("parseObject score", "5", parsed.get("score"));
        assertEquals("parseObject active", "true", parsed.get("active"));
        assertEquals("parseObject null", null, parsed.get("note"));
        assertEquals("parseObject escaped quote", "hi \"there\"", parsed.get("q"));
    }

    private static void testServiceTrie() {
        ServiceTrie trie = new ServiceTrie();
        trie.rebuild(sampleServices());

        assertEquals("Trie prefix 'home' matches 2", 2, trie.searchByPrefix("home", 10).size());
        assertEquals("Trie prefix 'HOME' case-insensitive", 2, trie.searchByPrefix("HOME", 10).size());
        assertEquals("Trie prefix limit 1", 1, trie.searchByPrefix("home", 1).size());
        assertEquals("Trie provider prefix 'cool'", 1, trie.searchByPrefix("cool", 10).size());
        assertEquals("Trie category prefix 'elec' matches 3", 3, trie.searchByPrefix("elec", 10).size());
        assertEquals("Trie blank prefix", 0, trie.searchByPrefix("   ", 10).size());
        assertEquals("Trie missing prefix", 0, trie.searchByPrefix("zzzz", 10).size());
    }

    private static void testCategoryHashIndex() {
        CategoryHashIndex idx = new CategoryHashIndex();
        idx.rebuild(sampleServices());

        assertEquals("Filter all", 4, idx.filter(null, null, null, null, null).size());
        assertEquals("Filter category Electrical", 2, idx.filter("Electrical", null, null, null, null).size());
        assertEquals("Filter location Bengaluru", 3, idx.filter(null, "bengaluru", null, null, null).size());
        assertEquals("Filter cost boundary 1100..2500", 3, idx.filter(null, null, 1100.0, 2500.0, null).size());
        assertEquals("Filter combined Bengaluru + STANDARD", 2, idx.filter(null, "Bengaluru", null, null, "STANDARD").size());
        assertEquals("Filter non-matching", 0, idx.filter("Plumbing", null, null, null, null).size());
        assertEquals("Filter minCost > maxCost returns empty", 0, idx.filter(null, null, 3000.0, 500.0, null).size());
    }

    private static void testTopRatedPriorityQueue() {
        TopRatedPriorityQueue pq = new TopRatedPriorityQueue();
        pq.rebuild(sampleServices());

        List<ServiceItem> top2 = pq.getTopN(2, null);
        assertEquals("Top 2 size", 2, top2.size());
        assertEquals("Top #1 is Split AC (4.8, 20 ratings)", 3, top2.get(0).getId());
        assertEquals("Top #2 is Home Wiring (4.8, 12 ratings)", 1, top2.get(1).getId());

        List<ServiceItem> topElec = pq.getTopN(5, "Electrical");
        assertEquals("Top Electrical count", 2, topElec.size());
        assertEquals("Top Electrical #1", 1, topElec.get(0).getId());
    }

    private static void testRecentActivityLinkedList() {
        RecentActivityLinkedList list = new RecentActivityLinkedList(3);
        list.record("A");
        list.record("B");
        list.record("C");
        list.record("D");
        assertEquals("Capacity bounded to 3", List.of("D", "C", "B"), list.getAll());
        list.record("B");
        assertEquals("Deduplicate moves B to front", List.of("B", "D", "C"), list.getAll());
        list.record("   ");
        assertEquals("Blank ignored", List.of("B", "D", "C"), list.getAll());
    }

    private static void testEngineWithInMemoryDAOs() throws SQLException {
        List<User> users = new ArrayList<>();
        List<ServiceItem> services = new ArrayList<>(sampleServices());
        List<ServiceOrder> orders = new ArrayList<>();
        List<Feedback> feedbacks = new ArrayList<>();
        List<Rating> ratings = new ArrayList<>();

        UserDAO userDAO = new UserDAO() {
            @Override public User create(User u) { u.setId(users.size() + 1); users.add(u); return u; }
            @Override public User findByEmail(String email) {
                return users.stream().filter(u -> u.getEmail().equalsIgnoreCase(email)).findFirst().orElse(null);
            }
        };
        ServiceDAO serviceDAO = new ServiceDAO() {
            @Override public List<ServiceItem> findAll() { return services; }
            @Override public ServiceItem findById(int id) {
                return services.stream().filter(s -> s.getId() == id).findFirst().orElse(null);
            }
        };
        OrderDAO orderDAO = new OrderDAO() {
            @Override public ServiceOrder create(ServiceOrder o) { o.setId(orders.size() + 1); orders.add(o); return o; }
        };
        FeedbackDAO feedbackDAO = new FeedbackDAO() {
            @Override public Feedback create(Feedback f) { f.setId(feedbacks.size() + 1); feedbacks.add(f); return f; }
        };
        RatingDAO ratingDAO = new RatingDAO() {
            @Override public void upsert(Rating r) {
                ratings.removeIf(x -> x.getUserId() == r.getUserId() && x.getServiceId() == r.getServiceId());
                ratings.add(r);
                ServiceItem s = services.stream().filter(x -> x.getId() == r.getServiceId()).findFirst().orElseThrow();
                s.setAvgRating(r.getScore());
                s.setRatingCount(s.getRatingCount() + 1);
            }
        };

        EServiceEngine engine = new EServiceEngine(userDAO, new CategoryDAO(), serviceDAO, orderDAO, feedbackDAO, ratingDAO);
        engine.refreshIndexes();

        // Register & Login
        User u = engine.register("Alice", "alice@test.com", "pass123", "9999999999", "Bengaluru");
        assertEquals("Registered role is USER", User.Role.USER, u.getRole());
        assertTrue("Login succeeds", engine.login("alice@test.com", "pass123") != null);
        assertTrue("Login wrong password fails", engine.login("alice@test.com", "wrong") == null);

        boolean dupFailed = false;
        try { engine.register("Alice2", "alice@test.com", "pass123", "999", "Pune"); }
        catch (IllegalArgumentException e) { dupFailed = true; }
        assertTrue("Duplicate email rejected", dupFailed);

        // Multi-word Trie + filter search
        List<ServiceItem> multi = engine.searchServices("home mesh", null, "Bengaluru", null, null, null);
        assertEquals("Multi-word search 'home mesh' finds NetPulse", 1, multi.size());
        assertEquals("Multi-word match ID", 4, multi.get(0).getId());

        // Order, Feedback, Rating
        ServiceOrder ord = engine.placeOrder(u.getId(), 4, ServiceOrder.OrderType.ORDER, "Morning slot");
        assertEquals("Order created", 1, ord.getId());

        Feedback fb = engine.addFeedback(u.getId(), 4, "Very fast setup!");
        assertEquals("Feedback created", 1, fb.getId());

        engine.addOrUpdateRating(u.getId(), 4, 5, "Great job");
        assertEquals("Service 4 rating updated in PriorityQueue", 4, engine.getTopRated(1, "Software").get(0).getId());

        boolean badRating = false;
        try { engine.addOrUpdateRating(u.getId(), 4, 6, "Too high"); }
        catch (IllegalArgumentException e) { badRating = true; }
        assertTrue("Out-of-range rating rejected", badRating);
    }

    private static void testHttpServerStaticAndHealth() throws Exception {
        EServicesServer server = new EServicesServer();
        server.start();
        HttpClient client = HttpClient.newHttpClient();

        HttpResponse<String> html = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:8080/")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals("GET / returns 200", 200, html.statusCode());
        assertTrue("GET / contains E-Services title", html.body().contains("E-Services (KT_ES_005)"));

        HttpResponse<String> css = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:8080/styles.css")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals("GET /styles.css returns 200", 200, css.statusCode());

        HttpResponse<String> js = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:8080/app.js")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals("GET /app.js returns 200", 200, js.statusCode());

        HttpResponse<String> health = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:8080/api/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals("GET /api/health returns 200", 200, health.statusCode());
        assertTrue("Health JSON has status ok", health.body().contains("\"status\":\"ok\""));
        server.stop();
    }

    private static void testHttpApiEndToEnd() throws Exception {
        List<User> users = new ArrayList<>();
        User admin = new User(1, "System Admin", "admin@eservices.com", PasswordUtil.sha256("admin123"), "9000000001", "Bengaluru", User.Role.ADMIN, null);
        users.add(admin);
        List<Category> categories = new ArrayList<>(List.of(
                new Category(1, "Electrical", "Wiring and panels"),
                new Category(2, "Electronics", "Appliances"),
                new Category(6, "Software", "IT support")
        ));
        List<ServiceItem> services = new ArrayList<>(sampleServices());
        List<ServiceOrder> orders = new ArrayList<>();
        List<Feedback> feedbacks = new ArrayList<>();
        List<Rating> ratings = new ArrayList<>();

        UserDAO userDAO = new UserDAO() {
            @Override public User create(User u) { u.setId(users.size() + 1); users.add(u); return u; }
            @Override public User findByEmail(String email) {
                return users.stream().filter(u -> u.getEmail().equalsIgnoreCase(email)).findFirst().orElse(null);
            }
        };
        CategoryDAO categoryDAO = new CategoryDAO() {
            @Override public List<Category> findAll() { return categories; }
            @Override public Category create(Category c) { c.setId(categories.size() + 10); categories.add(c); return c; }
        };
        ServiceDAO serviceDAO = new ServiceDAO() {
            @Override public List<ServiceItem> findAll() { return services; }
            @Override public ServiceItem findById(int id) {
                return services.stream().filter(s -> s.getId() == id).findFirst().orElse(null);
            }
            @Override public ServiceItem create(ServiceItem item) {
                item.setId(services.size() + 10);
                String catName = categories.stream().filter(c -> c.getId() == item.getCategoryId())
                        .map(Category::getName).findFirst().orElse("General");
                item.setCategoryName(catName);
                services.add(item);
                return item;
            }
            @Override public ServiceItem update(ServiceItem item) {
                ServiceItem existing = findById(item.getId());
                if (existing == null) return null;
                existing.setTitle(item.getTitle());
                existing.setCost(item.getCost());
                existing.setLocation(item.getLocation());
                return existing;
            }
            @Override public boolean delete(int id) {
                return services.removeIf(s -> s.getId() == id);
            }
        };
        OrderDAO orderDAO = new OrderDAO() {
            @Override public ServiceOrder create(ServiceOrder o) { o.setId(orders.size() + 1); orders.add(o); return o; }
            @Override public List<ServiceOrder> findByUserId(int userId) {
                return orders.stream().filter(o -> o.getUserId() == userId).toList();
            }
            @Override public List<ServiceOrder> findAll() { return orders; }
            @Override public boolean updateStatus(int orderId, ServiceOrder.Status status) {
                for (ServiceOrder o : orders) {
                    if (o.getId() == orderId) { o.setStatus(status); return true; }
                }
                return false;
            }
        };
        FeedbackDAO feedbackDAO = new FeedbackDAO() {
            @Override public Feedback create(Feedback f) { f.setId(feedbacks.size() + 1); feedbacks.add(f); return f; }
            @Override public List<Feedback> findByServiceId(int serviceId) {
                return feedbacks.stream().filter(f -> f.getServiceId() == serviceId).toList();
            }
        };
        RatingDAO ratingDAO = new RatingDAO() {
            @Override public void upsert(Rating r) {
                ratings.removeIf(x -> x.getUserId() == r.getUserId() && x.getServiceId() == r.getServiceId());
                ratings.add(r);
                ServiceItem s = services.stream().filter(x -> x.getId() == r.getServiceId()).findFirst().orElseThrow();
                s.setAvgRating(r.getScore());
                s.setRatingCount(s.getRatingCount() + 1);
            }
            @Override public List<Rating> findByServiceId(int serviceId) {
                return ratings.stream().filter(r -> r.getServiceId() == serviceId).toList();
            }
        };

        EServiceEngine engine = new EServiceEngine(userDAO, categoryDAO, serviceDAO, orderDAO, feedbackDAO, ratingDAO);
        engine.refreshIndexes();

        EServicesServer apiServer = new EServicesServer(engine, 18080);
        apiServer.start();
        try {
            HttpClient client = HttpClient.newHttpClient();
            String base = "http://localhost:18080";

            // Search & Autocomplete & Top Rated
            HttpResponse<String> svcRes = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/services?location=Bengaluru")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("GET /api/services returns 200", 200, svcRes.statusCode());
            assertTrue("GET /api/services count is 3", svcRes.body().contains("\"count\":3"));

            HttpResponse<String> autoRes = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/services/autocomplete?q=home")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("GET /api/services/autocomplete returns 200", 200, autoRes.statusCode());
            assertTrue("Autocomplete includes Home Wiring", autoRes.body().contains("Home Wiring"));

            HttpResponse<String> notFound = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/services/999")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("GET /api/services/999 returns 404", 404, notFound.statusCode());

            // Unauthenticated order rejected
            HttpResponse<String> unauthOrder = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/orders"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"serviceId\":1,\"orderType\":\"ORDER\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("Unauthenticated POST /api/orders returns 401", 401, unauthOrder.statusCode());

            // Register regular user
            HttpResponse<String> regRes = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/auth/register"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"fullName\":\"Bob\",\"email\":\"bob@test.com\",\"password\":\"pass123\",\"phone\":\"9888888888\",\"location\":\"Bengaluru\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("POST /api/auth/register returns 201", 201, regRes.statusCode());
            String userToken = extractJsonString(regRes.body(), "token");
            assertTrue("Register returns session token", userToken != null && !userToken.isBlank());

            // Place order as regular user
            HttpResponse<String> orderRes = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/orders"))
                            .header("Content-Type", "application/json")
                            .header("X-Session-Token", userToken)
                            .POST(HttpRequest.BodyPublishers.ofString("{\"serviceId\":1,\"orderType\":\"ORDER\",\"notes\":\"Need urgent\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("Authenticated POST /api/orders returns 201", 201, orderRes.statusCode());

            // Regular user blocked from admin endpoint
            HttpResponse<String> forbiddenRes = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/admin/categories"))
                            .header("Content-Type", "application/json")
                            .header("X-Session-Token", userToken)
                            .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Cleaning\",\"description\":\"Home\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("Regular user POST /api/admin/categories returns 403", 403, forbiddenRes.statusCode());

            // Admin login + CRUD
            HttpResponse<String> adminLogin = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/auth/login"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"admin@eservices.com\",\"password\":\"admin123\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("Admin login returns 200", 200, adminLogin.statusCode());
            String adminToken = extractJsonString(adminLogin.body(), "token");

            HttpResponse<String> adminCat = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/admin/categories"))
                            .header("Content-Type", "application/json")
                            .header("X-Session-Token", adminToken)
                            .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"Cleaning\",\"description\":\"Deep cleaning\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("Admin POST /api/admin/categories returns 201", 201, adminCat.statusCode());

            HttpResponse<String> adminSvc = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/admin/services"))
                            .header("Content-Type", "application/json")
                            .header("X-Session-Token", adminToken)
                            .POST(HttpRequest.BodyPublishers.ofString("{\"categoryId\":1,\"title\":\"Inverter Setup\",\"description\":\"UPS\",\"providerName\":\"PowerPro\",\"providerContact\":\"9991112223\",\"cost\":1800,\"qualityTier\":null,\"location\":\"Pune\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals("Admin POST /api/admin/services with null qualityTier defaults & returns 201", 201, adminSvc.statusCode());
        } finally {
            apiServer.stop();
        }
    }

    private static String extractJsonString(String json, String key) {
        String marker = "\"" + key + "\":\"";
        int start = json.indexOf(marker);
        if (start < 0) return null;
        start += marker.length();
        int end = json.indexOf('"', start);
        return end > start ? json.substring(start, end) : null;
    }
}
