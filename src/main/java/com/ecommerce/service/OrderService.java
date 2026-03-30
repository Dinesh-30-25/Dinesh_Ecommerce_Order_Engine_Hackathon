package com.ecommerce.service;

import com.ecommerce.engine.*;
import com.ecommerce.model.*;
import com.ecommerce.util.AuditLogger;

import java.util.*;
import java.util.stream.Collectors;

public class OrderService {
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final ProductService productService;
    private final CartService cartService;
    private final PaymentEngine paymentEngine;
    private final DiscountEngine discountEngine;
    private final EventBus eventBus;
    private final FraudDetector fraudDetector;
    private final AuditLogger auditLogger;

    // Task 19: idempotency keys
    private final Set<String> processedIdempotencyKeys = new HashSet<>();

    private int orderCounter = 1000;

    public OrderService(ProductService productService, CartService cartService,
                        PaymentEngine paymentEngine, DiscountEngine discountEngine,
                        EventBus eventBus, FraudDetector fraudDetector,
                        AuditLogger auditLogger) {
        this.productService = productService;
        this.cartService    = cartService;
        this.paymentEngine  = paymentEngine;
        this.discountEngine = discountEngine;
        this.eventBus       = eventBus;
        this.fraudDetector  = fraudDetector;
        this.auditLogger    = auditLogger;
    }

    // Task 5: Atomic order placement
    public Order placeOrder(String userId, String couponCode, String idempotencyKey) {
        // Task 19: Idempotency check
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            if (processedIdempotencyKeys.contains(idempotencyKey)) {
                System.out.println("  [IDEMPOTENCY] Duplicate order request detected. Ignoring.");
                auditLogger.log("DUPLICATE ORDER BLOCKED: user=" + userId + " key=" + idempotencyKey);
                return null;
            }
        }

        // Step 1: Validate cart
        if (cartService.isCartEmpty(userId)) {
            System.out.println("  [ERROR] Cart is empty.");
            return null;
        }
        Map<String, CartItem> cartItems = new HashMap<>(cartService.getCartItems(userId));

        // Step 2: Calculate total with discounts (Task 9)
        DiscountEngine.DiscountResult discount = discountEngine.calculate(cartItems, productService, couponCode);
        System.out.printf("  Original: ₹%.2f | Discount: ₹%.2f | Final: ₹%.2f%n",
                discount.originalTotal, discount.discountAmount, discount.finalTotal);
        System.out.println("  Discounts: " + discount.description);

        // Step 3: Lock and verify stock
        Map<String, Integer> stockSnapshot = new HashMap<>();
        List<String> lockedProducts = new ArrayList<>();

        try {
            for (Map.Entry<String, CartItem> entry : cartItems.entrySet()) {
                String productId = entry.getKey();
                int qty          = entry.getValue().getQuantity();
                Product p        = productService.getProduct(productId);
                if (p == null) { throw new RuntimeException("Product not found: " + productId); }
                stockSnapshot.put(productId, p.getStock());

                if (p.getAvailableStock() < qty && !lockedProducts.contains(productId)) {
                    throw new RuntimeException("Insufficient stock for: " + productId);
                }
                lockedProducts.add(productId);
            }

            // Step 4: Create order
            Map<String, Double> itemPrices = new HashMap<>();
            for (String pid : cartItems.keySet()) {
                Product p = productService.getProduct(pid);
                itemPrices.put(pid, p.getPrice());
            }

            Map<String, Integer> itemQtys = new HashMap<>();
            cartItems.forEach((k, v) -> itemQtys.put(k, v.getQuantity()));

            String orderId = "ORD-" + (++orderCounter);
            Order order = new Order(orderId, userId, itemQtys, itemPrices,
                    discount.originalTotal, discount.finalTotal,
                    discount.discountAmount, discount.couponApplied);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                order.setIdempotencyKey(idempotencyKey);
            }

            orders.put(orderId, order);
            auditLogger.log("ORDER_CREATED: " + orderId + " user=" + userId);
            eventBus.publish(new Event(Event.Type.ORDER_CREATED, orderId));

            // Transition to PENDING_PAYMENT
            order.transition(Order.State.PENDING_PAYMENT);

            // Task 17: Fraud detection
            boolean flagged = fraudDetector.checkFraud(userId, discount.finalTotal);
            order.setFlaggedFraud(flagged);

            // Task 6: Payment simulation
            boolean paymentSuccess = paymentEngine.processPayment(orderId, discount.finalTotal);

            if (!paymentSuccess) {
                // Task 7: Rollback
                System.out.println("  [ROLLBACK] Payment failed. Rolling back...");
                order.transition(Order.State.FAILED);
                // Restore stock (stock was reserved, not deducted yet — just mark order failed)
                // Release reservations
                for (Map.Entry<String, CartItem> entry : cartItems.entrySet()) {
                    Product p = productService.getProduct(entry.getKey());
                    if (p != null) p.release(entry.getValue().getQuantity());
                }
                auditLogger.log("ROLLBACK: Order " + orderId + " failed, stock restored");
                eventBus.publish(new Event(Event.Type.PAYMENT_FAILED, orderId));
                return order;
            }

            // Payment success: deduct stock permanently
            for (Map.Entry<String, CartItem> entry : cartItems.entrySet()) {
                Product p = productService.getProduct(entry.getKey());
                if (p != null) p.deductStock(entry.getValue().getQuantity());
                auditLogger.log("INVENTORY_UPDATED: " + entry.getKey() + " -" + entry.getValue().getQuantity());
                eventBus.publish(new Event(Event.Type.INVENTORY_UPDATED, entry.getKey()));
            }

            order.transition(Order.State.PAID);
            eventBus.publish(new Event(Event.Type.PAYMENT_SUCCESS, orderId));

            // Step 5: Clear cart
            cartService.clearCart(userId);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                processedIdempotencyKeys.add(idempotencyKey);
            }

            System.out.println("  [OK] Order placed: " + orderId);
            eventBus.processAll();
            return order;

        } catch (Exception e) {
            // Task 7: Rollback on any failure
            System.out.println("  [ROLLBACK] Error: " + e.getMessage() + ". Rolling back...");
            auditLogger.log("ROLLBACK: " + e.getMessage());
            for (String pid : lockedProducts) {
                CartItem ci = cartItems.get(pid);
                Product p   = productService.getProduct(pid);
                if (p != null && ci != null) p.release(ci.getQuantity());
            }
            return null;
        }
    }

    // Task 8: state transitions
    public boolean transitionOrder(String orderId, Order.State newState) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  [ERROR] Order not found."); return false; }
        boolean ok = order.transition(newState);
        if (ok) {
            auditLogger.log("ORDER STATE: " + orderId + " → " + newState);
            System.out.println("  [OK] Order " + orderId + " → " + newState);
        } else {
            System.out.println("  [ERROR] Invalid transition: " + order.getState() + " → " + newState);
        }
        return ok;
    }

    // Task 11: View/filter orders
    public void viewOrders(Order.State filter) {
        System.out.println("\n  === Orders" + (filter != null ? " [" + filter + "]" : "") + " ===");
        boolean found = false;
        for (Order o : orders.values()) {
            if (filter == null || o.getState() == filter) {
                System.out.println("  " + o);
                found = true;
            }
        }
        if (!found) System.out.println("  No orders found.");
    }

    public Order findOrder(String orderId) {
        Order o = orders.get(orderId);
        if (o == null) { System.out.println("  [ERROR] Order not found."); return null; }
        printOrderDetail(o);
        return o;
    }

    private void printOrderDetail(Order o) {
        System.out.println("\n  === Order Detail: " + o.getOrderId() + " ===");
        System.out.println("  User:    " + o.getUserId());
        System.out.println("  State:   " + o.getState());
        System.out.printf ("  Total:   ₹%.2f (original ₹%.2f, discount ₹%.2f)%n",
                o.getFinalTotal(), o.getOriginalTotal(), o.getDiscount());
        if (o.getCouponApplied() != null) System.out.println("  Coupon:  " + o.getCouponApplied());
        System.out.println("  Items:");
        o.getItems().forEach((pid, qty) -> {
            double price = o.getItemPrices().getOrDefault(pid, 0.0);
            int returned = o.getReturnedItems().getOrDefault(pid, 0);
            System.out.printf("    %-10s x%d @ ₹%.2f%s%n", pid, qty, price,
                    returned > 0 ? " (returned: " + returned + ")" : "");
        });
        if (o.isFlaggedFraud()) System.out.println("  [!] FRAUD FLAGGED");
    }

    // Task 12: Cancel order
    public boolean cancelOrder(String orderId) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  [ERROR] Order not found."); return false; }
        if (order.getState() == Order.State.CANCELLED) {
            System.out.println("  [ERROR] Order already cancelled.");
            return false;
        }
        boolean ok = order.transition(Order.State.CANCELLED);
        if (ok) {
            // Restore stock
            order.getItems().forEach((pid, qty) -> {
                Product p = productService.getProduct(pid);
                if (p != null) {
                    int returned = order.getReturnedItems().getOrDefault(pid, 0);
                    p.addStock(qty - returned);
                }
            });
            auditLogger.log("ORDER_CANCELLED: " + orderId + " stock restored");
            eventBus.publish(new Event(Event.Type.ORDER_CANCELLED, orderId));
            System.out.println("  [OK] Order cancelled and stock restored.");
        } else {
            System.out.println("  [ERROR] Cannot cancel order in state: " + order.getState());
        }
        return ok;
    }

    // Task 13: Partial return & refund
    public boolean returnItem(String orderId, String productId, int qty) {
        Order order = orders.get(orderId);
        if (order == null) { System.out.println("  [ERROR] Order not found."); return false; }
        if (order.getState() != Order.State.DELIVERED) {
            System.out.println("  [ERROR] Can only return delivered orders.");
            return false;
        }

        int ordered  = order.getItems().getOrDefault(productId, 0);
        int returned = order.getReturnedItems().getOrDefault(productId, 0);
        int canReturn = ordered - returned;

        if (qty > canReturn) {
            System.out.println("  [ERROR] Can return at most " + canReturn + " of " + productId);
            return false;
        }

        order.addReturn(productId, qty);
        Product p = productService.getProduct(productId);
        if (p != null) p.addStock(qty);

        double refund = qty * order.getItemPrices().getOrDefault(productId, 0.0);
        order.setFinalTotal(order.getFinalTotal() - refund);

        auditLogger.log("RETURN: " + orderId + " product=" + productId + " qty=" + qty + " refund=₹" + String.format("%.2f", refund));
        eventBus.publish(new Event(Event.Type.RETURN_PROCESSED, orderId + " " + productId));
        System.out.printf("  [OK] Return processed. Refund: ₹%.2f%n", refund);
        return true;
    }

    public Map<String, Order> getOrders() { return orders; }
}
