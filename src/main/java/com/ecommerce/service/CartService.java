package com.ecommerce.service;

import com.ecommerce.model.CartItem;
import com.ecommerce.model.Product;
import com.ecommerce.util.AuditLogger;

import java.util.*;

public class CartService {
    // userId -> (productId -> CartItem)
    private final Map<String, Map<String, CartItem>> carts = new HashMap<>();
    private final ProductService productService;
    private final AuditLogger auditLogger;

    public CartService(ProductService productService, AuditLogger auditLogger) {
        this.productService = productService;
        this.auditLogger = auditLogger;
    }

    private Map<String, CartItem> getCart(String userId) {
        return carts.computeIfAbsent(userId, k -> new LinkedHashMap<>());
    }

    public boolean addToCart(String userId, String productId, int qty) {
        Product p = productService.getProduct(productId);
        if (p == null) { System.out.println("  [ERROR] Product not found."); return false; }

        // Task 4: Logical locking for concurrency
        p.getLock().lock();
        try {
            Map<String, CartItem> cart = getCart(userId);
            int alreadyInCart = cart.containsKey(productId) ? cart.get(productId).getQuantity() : 0;
            int additionalNeeded = qty - alreadyInCart;

            if (additionalNeeded <= 0) {
                // Reducing qty — release difference
                int toRelease = alreadyInCart - qty;
                p.release(toRelease);
                cart.get(productId).setQuantity(qty);
                auditLogger.log(userId + " updated cart: " + productId + " qty=" + qty);
                System.out.println("  [OK] Cart updated.");
                return true;
            }

            // Task 10: Prevent purchase if stock=0
            if (p.getAvailableStock() == 0) {
                System.out.println("  [ERROR] Product out of stock.");
                return false;
            }

            // Task 3: Reserve stock
            if (!p.reserve(additionalNeeded)) {
                System.out.println("  [ERROR] Insufficient available stock. Available: " + p.getAvailableStock());
                return false;
            }

            if (cart.containsKey(productId)) {
                cart.get(productId).setQuantity(qty);
            } else {
                cart.put(productId, new CartItem(productId, qty));
            }
            auditLogger.log(userId + " added " + productId + " qty=" + qty + " to cart");
            System.out.println("  [OK] Added to cart.");
            return true;
        } finally {
            p.getLock().unlock();
        }
    }

    public boolean removeFromCart(String userId, String productId) {
        Map<String, CartItem> cart = getCart(userId);
        CartItem item = cart.remove(productId);
        if (item == null) { System.out.println("  [ERROR] Item not in cart."); return false; }

        Product p = productService.getProduct(productId);
        if (p != null) p.release(item.getQuantity()); // Task 3: Release reservation
        auditLogger.log(userId + " removed " + productId + " from cart");
        System.out.println("  [OK] Removed from cart.");
        return true;
    }

    public void viewCart(String userId) {
        Map<String, CartItem> cart = getCart(userId);
        if (cart.isEmpty()) { System.out.println("  Cart is empty."); return; }
        System.out.println("\n  === Cart for " + userId + " ===");
        double total = 0;
        for (CartItem item : cart.values()) {
            Product p = productService.getProduct(item.getProductId());
            double subtotal = p != null ? p.getPrice() * item.getQuantity() : 0;
            total += subtotal;
            System.out.printf("  %-10s %-20s x%d = ₹%.2f%n",
                    item.getProductId(),
                    p != null ? p.getName() : "?",
                    item.getQuantity(), subtotal);
        }
        System.out.printf("  %s%n  Total: ₹%.2f%n", "-".repeat(50), total);
    }

    public Map<String, CartItem> getCartItems(String userId) {
        return Collections.unmodifiableMap(getCart(userId));
    }

    public void clearCart(String userId) {
        carts.remove(userId);
    }

    public boolean isCartEmpty(String userId) {
        return getCart(userId).isEmpty();
    }
}
