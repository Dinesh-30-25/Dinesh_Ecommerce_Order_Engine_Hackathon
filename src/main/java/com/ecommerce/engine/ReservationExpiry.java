package com.ecommerce.engine;

import com.ecommerce.model.Product;
import com.ecommerce.service.CartService;
import com.ecommerce.service.ProductService;
import com.ecommerce.util.AuditLogger;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class ReservationExpiry {
    // userId -> expiry time
    private final Map<String, LocalDateTime> cartExpiry = new HashMap<>();
    private static final int EXPIRY_SECONDS = 300; // 5 minutes

    private final CartService cartService;
    private final ProductService productService;
    private final AuditLogger auditLogger;

    public ReservationExpiry(CartService cartService, ProductService productService, AuditLogger auditLogger) {
        this.cartService    = cartService;
        this.productService = productService;
        this.auditLogger    = auditLogger;
    }

    public void refreshExpiry(String userId) {
        cartExpiry.put(userId, LocalDateTime.now().plusSeconds(EXPIRY_SECONDS));
    }

    public void checkAndExpire() {
        LocalDateTime now = LocalDateTime.now();
        Iterator<Map.Entry<String, LocalDateTime>> it = cartExpiry.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (now.isAfter(entry.getValue())) {
                String userId = entry.getKey();
                // Release all reserved stock for this user's cart
                var items = cartService.getCartItems(userId);
                for (var cartItem : items.entrySet()) {
                    Product p = productService.getProduct(cartItem.getKey());
                    if (p != null) p.release(cartItem.getValue().getQuantity());
                }
                cartService.clearCart(userId);
                auditLogger.log("RESERVATION EXPIRED: Cart cleared for user " + userId);
                System.out.println("  [EXPIRY] Cart reservation expired for user: " + userId);
                it.remove();
            }
        }
    }

    public String getExpiry(String userId) {
        LocalDateTime exp = cartExpiry.get(userId);
        return exp != null ? exp.toLocalTime().toString() : "No active reservation";
    }
}
