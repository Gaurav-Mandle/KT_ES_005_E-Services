package com.eservices.service;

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
import com.eservices.util.PasswordUtil;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Core application service coordinating JDBC DAOs with in-memory Data Structures
 * (ServiceTrie, CategoryHashIndex, TopRatedPriorityQueue, RecentActivityLinkedList).
 */
public class EServiceEngine {
    private final UserDAO userDAO;
    private final CategoryDAO categoryDAO;
    private final ServiceDAO serviceDAO;
    private final OrderDAO orderDAO;
    private final FeedbackDAO feedbackDAO;
    private final RatingDAO ratingDAO;

    private final ServiceTrie serviceTrie = new ServiceTrie();
    private final CategoryHashIndex categoryIndex = new CategoryHashIndex();
    private final TopRatedPriorityQueue topRatedQueue = new TopRatedPriorityQueue();
    private final RecentActivityLinkedList recentActivity = new RecentActivityLinkedList(15);

    public EServiceEngine() {
        this(new UserDAO(), new CategoryDAO(), new ServiceDAO(), new OrderDAO(), new FeedbackDAO(), new RatingDAO());
    }

    public EServiceEngine(UserDAO userDAO, CategoryDAO categoryDAO, ServiceDAO serviceDAO,
                          OrderDAO orderDAO, FeedbackDAO feedbackDAO, RatingDAO ratingDAO) {
        this.userDAO = userDAO;
        this.categoryDAO = categoryDAO;
        this.serviceDAO = serviceDAO;
        this.orderDAO = orderDAO;
        this.feedbackDAO = feedbackDAO;
        this.ratingDAO = ratingDAO;
    }

    public synchronized void refreshIndexes() throws SQLException {
        List<ServiceItem> all = serviceDAO.findAll();
        rebuildIndexes(all);
    }

    protected synchronized void rebuildIndexes(List<ServiceItem> all) {
        serviceTrie.rebuild(all);
        categoryIndex.rebuild(all);
        topRatedQueue.rebuild(all);
    }

    // --- Module A: Registration & Login ---

    public User register(String fullName, String email, String password, String phone, String location) throws SQLException {
        if (isBlank(fullName) || isBlank(email) || isBlank(password) || isBlank(phone) || isBlank(location)) {
            throw new IllegalArgumentException("All registration fields (fullName, email, password, phone, location) are required.");
        }
        String normalizedEmail = email.trim().toLowerCase();
        if (!normalizedEmail.contains("@") || !normalizedEmail.contains(".")) {
            throw new IllegalArgumentException("Invalid email address.");
        }
        if (password.length() < 4) {
            throw new IllegalArgumentException("Password must be at least 4 characters.");
        }
        if (userDAO.findByEmail(normalizedEmail) != null) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(PasswordUtil.sha256(password));
        user.setPhone(phone.trim());
        user.setLocation(location.trim());
        user.setRole(User.Role.USER);

        User created = userDAO.create(user);
        recentActivity.record("New user registered: " + created.getFullName());
        return created;
    }

    public User login(String email, String password) throws SQLException {
        if (isBlank(email) || isBlank(password)) {
            throw new IllegalArgumentException("Email and password are required.");
        }
        User user = userDAO.findByEmail(email.trim().toLowerCase());
        if (user == null) {
            return null;
        }
        String hash = PasswordUtil.sha256(password);
        if (!hash.equalsIgnoreCase(user.getPasswordHash())) {
            return null;
        }
        recentActivity.record("User signed in: " + user.getFullName() + " (" + user.getRole() + ")");
        return user;
    }

    // --- Module B: Search & Discovery ---

    public List<ServiceItem> searchServices(String query, String category, String location,
                                            Double minCost, Double maxCost, String qualityTier) {
        List<ServiceItem> filtered = categoryIndex.filter(category, location, minCost, maxCost, qualityTier);

        if (!isBlank(query)) {
            String trimmed = query.trim();
            List<ServiceItem> trieMatches = searchTrieWithTokens(trimmed, 200);
            Set<Integer> allowedIds = new LinkedHashSet<>();
            for (ServiceItem item : filtered) {
                allowedIds.add(item.getId());
            }
            List<ServiceItem> combined = new ArrayList<>();
            for (ServiceItem match : trieMatches) {
                if (allowedIds.contains(match.getId())) {
                    combined.add(match);
                }
            }
            recentActivity.record("Searched: \"" + trimmed + "\"" + (!isBlank(category) ? " in " + category : ""));
            return combined;
        }

        if (!isBlank(category) || !isBlank(location) || minCost != null || maxCost != null || !isBlank(qualityTier)) {
            StringBuilder desc = new StringBuilder("Filtered");
            if (!isBlank(category)) desc.append(" category=").append(category.trim());
            if (!isBlank(location)) desc.append(" location=").append(location.trim());
            if (!isBlank(qualityTier)) desc.append(" tier=").append(qualityTier.trim());
            recentActivity.record(desc.toString());
        }
        return filtered;
    }

    private List<ServiceItem> searchTrieWithTokens(String query, int limit) {
        List<ServiceItem> direct = serviceTrie.searchByPrefix(query, limit);
        if (!direct.isEmpty() || !query.contains(" ")) {
            return direct;
        }
        String[] tokens = query.split("\\s+");
        Set<Integer> intersection = null;
        List<ServiceItem> ordered = new ArrayList<>();
        for (String token : tokens) {
            if (token.isBlank()) continue;
            List<ServiceItem> tokenMatches = serviceTrie.searchByPrefix(token, limit);
            Set<Integer> ids = new LinkedHashSet<>();
            for (ServiceItem item : tokenMatches) {
                ids.add(item.getId());
            }
            if (intersection == null) {
                intersection = ids;
                ordered = tokenMatches;
            } else {
                intersection.retainAll(ids);
            }
        }
        if (intersection == null) return List.of();
        List<ServiceItem> result = new ArrayList<>();
        for (ServiceItem item : ordered) {
            if (intersection.contains(item.getId())) {
                result.add(item);
            }
        }
        return result;
    }

    public List<ServiceItem> autocomplete(String prefix, int limit) {
        return serviceTrie.searchByPrefix(prefix, Math.max(1, Math.min(limit, 25)));
    }

    public List<ServiceItem> getTopRated(int limit, String category) {
        return topRatedQueue.getTopN(Math.max(1, Math.min(limit, 50)), category);
    }

    public List<String> getRecentActivity() {
        return recentActivity.getAll();
    }

    public ServiceItem getServiceById(int id) throws SQLException {
        ServiceItem cached = categoryIndex.getById(id);
        if (cached != null) {
            return cached;
        }
        return serviceDAO.findById(id);
    }

    // --- Categories & Administration (Module D) ---

    public List<Category> getCategories() throws SQLException {
        return categoryDAO.findAll();
    }

    public Category addCategory(String name, String description) throws SQLException {
        if (isBlank(name)) {
            throw new IllegalArgumentException("Category name is required.");
        }
        Category cat = new Category();
        cat.setName(name.trim());
        cat.setDescription(description != null ? description.trim() : "");
        Category created = categoryDAO.create(cat);
        recentActivity.record("Admin added category: " + created.getName());
        return created;
    }

    public ServiceItem addService(ServiceItem item) throws SQLException {
        validateServiceItem(item);
        ServiceItem created = serviceDAO.create(item);
        refreshIndexes();
        recentActivity.record("Admin added service: " + created.getTitle());
        return created;
    }

    public ServiceItem updateService(ServiceItem item) throws SQLException {
        if (item.getId() <= 0) {
            throw new IllegalArgumentException("Valid service ID is required.");
        }
        validateServiceItem(item);
        ServiceItem updated = serviceDAO.update(item);
        if (updated == null) {
            throw new IllegalArgumentException("Service not found with ID: " + item.getId());
        }
        refreshIndexes();
        recentActivity.record("Admin updated service: " + updated.getTitle());
        return updated;
    }

    public boolean deleteService(int id) throws SQLException {
        boolean deleted = serviceDAO.delete(id);
        if (deleted) {
            refreshIndexes();
            recentActivity.record("Admin removed service #" + id);
        }
        return deleted;
    }

    private void validateServiceItem(ServiceItem item) {
        if (item.getCategoryId() <= 0) {
            throw new IllegalArgumentException("Category ID is required.");
        }
        if (isBlank(item.getTitle()) || isBlank(item.getProviderName()) || isBlank(item.getProviderContact()) || isBlank(item.getLocation())) {
            throw new IllegalArgumentException("Title, providerName, providerContact, and location are required.");
        }
        if (item.getCost() < 0) {
            throw new IllegalArgumentException("Cost cannot be negative.");
        }
        if (item.getQualityTier() == null) {
            item.setQualityTier(ServiceItem.QualityTier.STANDARD);
        }
    }

    // --- Orders & Contact Requests ---

    public ServiceOrder placeOrder(int userId, int serviceId, ServiceOrder.OrderType orderType, String notes) throws SQLException {
        ServiceItem service = getServiceById(serviceId);
        if (service == null) {
            throw new IllegalArgumentException("Service not found: " + serviceId);
        }
        ServiceOrder order = new ServiceOrder();
        order.setUserId(userId);
        order.setServiceId(serviceId);
        order.setOrderType(orderType != null ? orderType : ServiceOrder.OrderType.ORDER);
        order.setNotes(notes != null ? notes.trim() : "");
        order.setStatus(ServiceOrder.Status.PENDING);

        ServiceOrder created = orderDAO.create(order);
        recentActivity.record((order.getOrderType() == ServiceOrder.OrderType.CONTACT_REQUEST ? "Contact request" : "Order")
                + " placed for " + service.getTitle());
        return created;
    }

    public List<ServiceOrder> getUserOrders(int userId) throws SQLException {
        return orderDAO.findByUserId(userId);
    }

    public List<ServiceOrder> getAllOrders() throws SQLException {
        return orderDAO.findAll();
    }

    public boolean updateOrderStatus(int orderId, ServiceOrder.Status status) throws SQLException {
        if (status == null) {
            throw new IllegalArgumentException("Order status is required.");
        }
        boolean ok = orderDAO.updateStatus(orderId, status);
        if (ok) {
            recentActivity.record("Order #" + orderId + " marked " + status.name());
        }
        return ok;
    }

    // --- Module C: Feedback ---

    public Feedback addFeedback(int userId, int serviceId, String comment) throws SQLException {
        if (isBlank(comment)) {
            throw new IllegalArgumentException("Feedback comment cannot be empty.");
        }
        ServiceItem service = getServiceById(serviceId);
        if (service == null) {
            throw new IllegalArgumentException("Service not found: " + serviceId);
        }
        Feedback f = new Feedback();
        f.setUserId(userId);
        f.setServiceId(serviceId);
        f.setComment(comment.trim());
        Feedback created = feedbackDAO.create(f);
        recentActivity.record("Feedback posted on " + service.getTitle());
        return created;
    }

    public List<Feedback> getFeedbacks(int serviceId) throws SQLException {
        return feedbackDAO.findByServiceId(serviceId);
    }

    // --- Module E: Ratings ---

    public void addOrUpdateRating(int userId, int serviceId, int score, String review) throws SQLException {
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("Rating score must be between 1 and 5.");
        }
        ServiceItem service = getServiceById(serviceId);
        if (service == null) {
            throw new IllegalArgumentException("Service not found: " + serviceId);
        }
        Rating r = new Rating();
        r.setUserId(userId);
        r.setServiceId(serviceId);
        r.setScore(score);
        r.setReview(review != null ? review.trim() : "");
        ratingDAO.upsert(r);
        refreshIndexes();
        recentActivity.record("Rated " + service.getTitle() + " (" + score + "/5)");
    }

    public List<Rating> getRatings(int serviceId) throws SQLException {
        return ratingDAO.findByServiceId(serviceId);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
