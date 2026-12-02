package com.eservices.cli;

import com.eservices.model.Category;
import com.eservices.model.Feedback;
import com.eservices.model.Rating;
import com.eservices.model.ServiceItem;
import com.eservices.model.ServiceOrder;
import com.eservices.model.User;
import com.eservices.service.EServiceEngine;

import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

/**
 * Interactive Console Client for E-Services (KT_ES_005).
 */
public class ConsoleApp {
    private static final EServiceEngine engine = new EServiceEngine();
    private static final Scanner scanner = new Scanner(System.in);
    private static User currentUser = null;

    public static void main(String[] args) {
        System.out.println("=== E-Services (KT_ES_005) Console Client ===");
        try {
            engine.refreshIndexes();
            System.out.println("Connected to MySQL and loaded service indexes.");
        } catch (SQLException e) {
            System.err.println("Failed to connect to MySQL: " + e.getMessage());
            System.err.println("Make sure MySQL is running and sql/schema.sql is imported.");
            return;
        }

        while (true) {
            if (currentUser == null) {
                showGuestMenu();
            } else if (currentUser.getRole() == User.Role.ADMIN) {
                showAdminMenu();
            } else {
                showUserMenu();
            }
        }
    }

    private static void showGuestMenu() {
        System.out.println("\n1. Login  2. Register  3. Browse/Search Services  4. Top Rated  0. Exit");
        System.out.print("Choice: ");
        String choice = scanner.nextLine().trim();
        try {
            switch (choice) {
                case "1" -> doLogin();
                case "2" -> doRegister();
                case "3" -> doSearch();
                case "4" -> doTopRated();
                case "0" -> System.exit(0);
                default -> System.out.println("Invalid option.");
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void showUserMenu() {
        System.out.println("\nLogged in as " + currentUser.getFullName() + " [USER]");
        System.out.println("1. Search Services  2. Top Rated  3. Order/Contact Service  4. My Orders");
        System.out.println("5. Submit Feedback  6. Rate Service  7. Recent Activity  8. Logout  0. Exit");
        System.out.print("Choice: ");
        String choice = scanner.nextLine().trim();
        try {
            switch (choice) {
                case "1" -> doSearch();
                case "2" -> doTopRated();
                case "3" -> doOrder();
                case "4" -> doMyOrders();
                case "5" -> doFeedback();
                case "6" -> doRate();
                case "7" -> engine.getRecentActivity().forEach(a -> System.out.println(" - " + a));
                case "8" -> currentUser = null;
                case "0" -> System.exit(0);
                default -> System.out.println("Invalid option.");
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void showAdminMenu() {
        System.out.println("\nLogged in as " + currentUser.getFullName() + " [ADMIN]");
        System.out.println("1. Search Services  2. Add Category  3. Add Service  4. Delete Service");
        System.out.println("5. View All Orders  6. Update Order Status  7. Logout  0. Exit");
        System.out.print("Choice: ");
        String choice = scanner.nextLine().trim();
        try {
            switch (choice) {
                case "1" -> doSearch();
                case "2" -> doAddCategory();
                case "3" -> doAddService();
                case "4" -> doDeleteService();
                case "5" -> doAllOrders();
                case "6" -> doUpdateOrderStatus();
                case "7" -> currentUser = null;
                case "0" -> System.exit(0);
                default -> System.out.println("Invalid option.");
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void doLogin() throws SQLException {
        System.out.print("Email: ");
        String email = scanner.nextLine();
        System.out.print("Password: ");
        String pwd = scanner.nextLine();
        User u = engine.login(email, pwd);
        if (u == null) {
            System.out.println("Invalid credentials.");
        } else {
            currentUser = u;
            System.out.println("Welcome, " + u.getFullName() + "!");
        }
    }

    private static void doRegister() throws SQLException {
        System.out.print("Full Name: ");
        String name = scanner.nextLine();
        System.out.print("Email: ");
        String email = scanner.nextLine();
        System.out.print("Password: ");
        String pwd = scanner.nextLine();
        System.out.print("Phone: ");
        String phone = scanner.nextLine();
        System.out.print("Location: ");
        String loc = scanner.nextLine();
        currentUser = engine.register(name, email, pwd, phone, loc);
        System.out.println("Registered and logged in as " + currentUser.getFullName());
    }

    private static void doSearch() {
        System.out.print("Keyword (blank for all): ");
        String q = scanner.nextLine();
        System.out.print("Category (blank for all): ");
        String cat = scanner.nextLine();
        System.out.print("Location (blank for all): ");
        String loc = scanner.nextLine();
        System.out.print("Max Cost (blank for no limit): ");
        String maxStr = scanner.nextLine();
        Double maxCost = maxStr.isBlank() ? null : Double.parseDouble(maxStr);
        List<ServiceItem> list = engine.searchServices(q, cat, loc, null, maxCost, null);
        if (list.isEmpty()) {
            System.out.println("No services matched.");
            return;
        }
        for (ServiceItem s : list) {
            System.out.printf("#%d [%s] %s | Provider: %s (%s) | Rs.%.2f | %s | %s | Rating: %.1f (%d)%n",
                    s.getId(), s.getCategoryName(), s.getTitle(), s.getProviderName(), s.getProviderContact(),
                    s.getCost(), s.getQualityTier(), s.getLocation(), s.getAvgRating(), s.getRatingCount());
        }
    }

    private static void doTopRated() {
        List<ServiceItem> top = engine.getTopRated(5, null);
        System.out.println("--- Top Rated Services ---");
        for (ServiceItem s : top) {
            System.out.printf("#%d %s (%s) - %.1f/5 (%d ratings) - Rs.%.2f%n",
                    s.getId(), s.getTitle(), s.getProviderName(), s.getAvgRating(), s.getRatingCount(), s.getCost());
        }
    }

    private static void doOrder() throws SQLException {
        System.out.print("Service ID: ");
        int id = Integer.parseInt(scanner.nextLine().trim());
        System.out.print("Type (ORDER / CONTACT_REQUEST): ");
        ServiceOrder.OrderType type = ServiceOrder.OrderType.valueOf(scanner.nextLine().trim().toUpperCase());
        System.out.print("Notes: ");
        String notes = scanner.nextLine();
        ServiceOrder o = engine.placeOrder(currentUser.getId(), id, type, notes);
        System.out.println("Created Order #" + o.getId() + " (" + o.getStatus() + ")");
    }

    private static void doMyOrders() throws SQLException {
        List<ServiceOrder> orders = engine.getUserOrders(currentUser.getId());
        for (ServiceOrder o : orders) {
            System.out.printf("Order #%d | %s | %s | %s | %s%n",
                    o.getId(), o.getServiceTitle(), o.getOrderType(), o.getStatus(), o.getNotes());
        }
    }

    private static void doFeedback() throws SQLException {
        System.out.print("Service ID: ");
        int id = Integer.parseInt(scanner.nextLine().trim());
        System.out.print("Comment: ");
        String comment = scanner.nextLine();
        Feedback f = engine.addFeedback(currentUser.getId(), id, comment);
        System.out.println("Feedback #" + f.getId() + " saved.");
    }

    private static void doRate() throws SQLException {
        System.out.print("Service ID: ");
        int id = Integer.parseInt(scanner.nextLine().trim());
        System.out.print("Score (1-5): ");
        int score = Integer.parseInt(scanner.nextLine().trim());
        System.out.print("Review: ");
        String review = scanner.nextLine();
        engine.addOrUpdateRating(currentUser.getId(), id, score, review);
        System.out.println("Rating saved.");
    }

    private static void doAddCategory() throws SQLException {
        System.out.print("Category Name: ");
        String name = scanner.nextLine();
        System.out.print("Description: ");
        String desc = scanner.nextLine();
        Category c = engine.addCategory(name, desc);
        System.out.println("Added category #" + c.getId() + ": " + c.getName());
    }

    private static void doAddService() throws SQLException {
        engine.getCategories().forEach(c -> System.out.println(c.getId() + ": " + c.getName()));
        ServiceItem s = new ServiceItem();
        System.out.print("Category ID: ");
        s.setCategoryId(Integer.parseInt(scanner.nextLine().trim()));
        System.out.print("Title: ");
        s.setTitle(scanner.nextLine());
        System.out.print("Description: ");
        s.setDescription(scanner.nextLine());
        System.out.print("Provider Name: ");
        s.setProviderName(scanner.nextLine());
        System.out.print("Provider Contact: ");
        s.setProviderContact(scanner.nextLine());
        System.out.print("Cost: ");
        s.setCost(Double.parseDouble(scanner.nextLine().trim()));
        System.out.print("Quality (BASIC/STANDARD/PREMIUM): ");
        s.setQualityTier(ServiceItem.QualityTier.valueOf(scanner.nextLine().trim().toUpperCase()));
        System.out.print("Location: ");
        s.setLocation(scanner.nextLine());
        ServiceItem created = engine.addService(s);
        System.out.println("Added service #" + created.getId());
    }

    private static void doDeleteService() throws SQLException {
        System.out.print("Service ID to delete: ");
        int id = Integer.parseInt(scanner.nextLine().trim());
        System.out.println(engine.deleteService(id) ? "Deleted." : "Not found.");
    }

    private static void doAllOrders() throws SQLException {
        for (ServiceOrder o : engine.getAllOrders()) {
            System.out.printf("Order #%d | User: %s | Service: %s | Type: %s | Status: %s%n",
                    o.getId(), o.getUserName(), o.getServiceTitle(), o.getOrderType(), o.getStatus());
        }
    }

    private static void doUpdateOrderStatus() throws SQLException {
        System.out.print("Order ID: ");
        int id = Integer.parseInt(scanner.nextLine().trim());
        System.out.print("Status (PENDING/CONFIRMED/COMPLETED/CANCELLED): ");
        ServiceOrder.Status status = ServiceOrder.Status.valueOf(scanner.nextLine().trim().toUpperCase());
        System.out.println(engine.updateOrderStatus(id, status) ? "Updated." : "Order not found.");
    }
}
