package com.ecommerce;

import com.ecommerce.engine.*;
import com.ecommerce.model.Order;
import com.ecommerce.service.*;
import com.ecommerce.util.AuditLogger;

import java.util.Scanner;

public class Main {
    // Services (Task 20: Microservice simulation — loose coupling via composition)
    private static final AuditLogger        auditLogger   = new AuditLogger();
    private static final ProductService     productService = new ProductService(auditLogger);
    private static final CartService        cartService    = new CartService(productService, auditLogger);
    private static final PaymentEngine      paymentEngine  = new PaymentEngine(auditLogger);
    private static final DiscountEngine     discountEngine = new DiscountEngine();
    private static final EventBus           eventBus       = new EventBus(auditLogger);
    private static final FraudDetector      fraudDetector  = new FraudDetector(auditLogger);
    private static final OrderService       orderService   = new OrderService(
            productService, cartService, paymentEngine, discountEngine,
            eventBus, fraudDetector, auditLogger);
    private static final ConcurrencySimulator concurrencySimulator =
            new ConcurrencySimulator(productService, cartService, auditLogger);
    private static final ReservationExpiry  reservationExpiry =
            new ReservationExpiry(cartService, productService, auditLogger);

    private static final Scanner scanner = new Scanner(System.in);
    private static String currentUserId  = "USER_1";

    public static void main(String[] args) {
        seedData();
        System.out.println("\n  ╔══════════════════════════════════════════╗");
        System.out.println("  ║  Distributed E-Commerce Order Engine    ║");
        System.out.println("  ╚══════════════════════════════════════════╝");
        System.out.println("  Current User: " + currentUserId);

        while (true) {
            reservationExpiry.checkAndExpire(); // Task 15: check on each loop
            printMenu();
            int choice = readInt("  Enter choice: ");
            System.out.println();
            switch (choice) {
                case 1  -> addProduct();
                case 2  -> productService.viewProducts();
                case 3  -> addToCart();
                case 4  -> removeFromCart();
                case 5  -> cartService.viewCart(currentUserId);
                case 6  -> applyCouponAndOrder();
                case 7  -> placeOrder();
                case 8  -> cancelOrder();
                case 9  -> viewOrders();
                case 10 -> productService.showLowStock(5);
                case 11 -> returnItem();
                case 12 -> simulateConcurrency();
                case 13 -> auditLogger.printAll();
                case 14 -> toggleFailureMode();
                case 15 -> switchUser();
                case 16 -> advanceOrderState();
                case 17 -> idempotencyDemo();
                case 0  -> { System.out.println("  Goodbye!"); return; }
                default -> System.out.println("  Invalid choice.");
            }
            System.out.println();
        }
    }

    static void printMenu() {
        System.out.println("\n  ─────────────────────────────────────");
        System.out.println("  User: " + currentUserId + (paymentEngine.isFailureModeOn() ? "  [FAILURE MODE ON]" : ""));
        System.out.println("  ─────────────────────────────────────");
        System.out.println("  1.  Add Product         2.  View Products");
        System.out.println("  3.  Add to Cart         4.  Remove from Cart");
        System.out.println("  5.  View Cart           6.  Place Order (with coupon)");
        System.out.println("  7.  Place Order         8.  Cancel Order");
        System.out.println("  9.  View Orders         10. Low Stock Alert");
        System.out.println("  11. Return Product      12. Simulate Concurrency");
        System.out.println("  13. View Logs           14. Toggle Failure Mode");
        System.out.println("  15. Switch User         16. Advance Order State");
        System.out.println("  17. Idempotency Demo    0.  Exit");
        System.out.println("  ─────────────────────────────────────");
    }

    // ── Menu Actions ─────────────────────────────────────────────────────────

    static void addProduct() {
        System.out.print("  Product ID: ");   String id    = scanner.nextLine().trim();
        System.out.print("  Name: ");         String name  = scanner.nextLine().trim();
        double price = readDouble("  Price: ₹");
        int stock    = readInt("  Stock qty: ");
        productService.addProduct(id, name, price, stock);
    }

    static void addToCart() {
        System.out.print("  Product ID: "); String pid = scanner.nextLine().trim();
        int qty = readInt("  Quantity: ");
        cartService.addToCart(currentUserId, pid, qty);
        reservationExpiry.refreshExpiry(currentUserId);
    }

    static void removeFromCart() {
        System.out.print("  Product ID: "); String pid = scanner.nextLine().trim();
        cartService.removeFromCart(currentUserId, pid);
    }

    static void applyCouponAndOrder() {
        System.out.print("  Coupon code (or Enter to skip): ");
        String coupon = scanner.nextLine().trim();
        System.out.print("  Idempotency key (or Enter to skip): ");
        String ikey = scanner.nextLine().trim();
        Order order = orderService.placeOrder(currentUserId, coupon, ikey);
        if (order != null) System.out.println("  Order: " + order);
    }

    static void placeOrder() {
        Order order = orderService.placeOrder(currentUserId, null, null);
        if (order != null) System.out.println("  Order: " + order);
    }

    static void cancelOrder() {
        System.out.print("  Order ID: "); String oid = scanner.nextLine().trim();
        orderService.cancelOrder(oid);
    }

    static void viewOrders() {
        System.out.println("  Filter: 1=All  2=PAID  3=CANCELLED  4=FAILED  5=DELIVERED");
        int f = readInt("  Choice: ");
        Order.State filter = switch (f) {
            case 2 -> Order.State.PAID;
            case 3 -> Order.State.CANCELLED;
            case 4 -> Order.State.FAILED;
            case 5 -> Order.State.DELIVERED;
            default -> null;
        };
        orderService.viewOrders(filter);
        System.out.print("\n  Search by ID? (Enter ID or blank to skip): ");
        String id = scanner.nextLine().trim();
        if (!id.isBlank()) orderService.findOrder(id);
    }

    static void returnItem() {
        System.out.print("  Order ID: ");   String oid = scanner.nextLine().trim();
        System.out.print("  Product ID: "); String pid = scanner.nextLine().trim();
        int qty = readInt("  Return qty: ");
        orderService.returnItem(oid, pid, qty);
    }

    static void simulateConcurrency() {
        System.out.print("  Product ID to contest: "); String pid = scanner.nextLine().trim();
        int users = readInt("  Number of competing users: ");
        String[] userIds = new String[users];
        int[] qtys       = new int[users];
        for (int i = 0; i < users; i++) {
            userIds[i] = "SIM_USER_" + (i + 1);
            qtys[i]    = readInt("  Qty for " + userIds[i] + ": ");
        }
        concurrencySimulator.simulate(pid, userIds, qtys);
    }

    static void toggleFailureMode() {
        paymentEngine.setFailureMode(!paymentEngine.isFailureModeOn());
    }

    static void switchUser() {
        System.out.print("  Enter User ID: "); currentUserId = scanner.nextLine().trim();
        System.out.println("  Switched to: " + currentUserId);
    }

    static void advanceOrderState() {
        System.out.print("  Order ID: "); String oid = scanner.nextLine().trim();
        System.out.println("  New state: 1=SHIPPED  2=DELIVERED  3=CANCELLED");
        int s = readInt("  Choice: ");
        Order.State ns = switch (s) {
            case 1 -> Order.State.SHIPPED;
            case 2 -> Order.State.DELIVERED;
            case 3 -> Order.State.CANCELLED;
            default -> null;
        };
        if (ns != null) orderService.transitionOrder(oid, ns);
    }

    static void idempotencyDemo() {
        System.out.println("  [DEMO] Placing same order twice with same idempotency key...");
        cartService.viewCart(currentUserId);
        if (cartService.isCartEmpty(currentUserId)) {
            System.out.println("  Cart is empty. Add items first.");
            return;
        }
        String key = "IDEM-" + System.currentTimeMillis();
        System.out.println("  Idempotency key: " + key);
        orderService.placeOrder(currentUserId, null, key);
        orderService.placeOrder(currentUserId, null, key); // should be blocked
    }

    // ── Seed Data ─────────────────────────────────────────────────────────────

    static void seedData() {
        productService.addProduct("P001", "Laptop",        65000, 10);
        productService.addProduct("P002", "Headphones",    2500,  25);
        productService.addProduct("P003", "Mechanical Keyboard", 4500, 15);
        productService.addProduct("P004", "USB-C Hub",    1800,   3);
        productService.addProduct("P005", "Webcam",       3200,   0);
        System.out.println("  [SEED] Sample products loaded.\n");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try { return Integer.parseInt(scanner.nextLine().trim()); }
            catch (NumberFormatException e) { System.out.println("  Please enter a valid number."); }
        }
    }

    static double readDouble(String prompt) {
        while (true) {
            System.out.print(prompt);
            try { return Double.parseDouble(scanner.nextLine().trim()); }
            catch (NumberFormatException e) { System.out.println("  Please enter a valid number."); }
        }
    }
}
