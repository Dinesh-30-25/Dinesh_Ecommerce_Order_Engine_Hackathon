package com.ecommerce.engine;

import com.ecommerce.model.Product;
import com.ecommerce.service.CartService;
import com.ecommerce.service.ProductService;
import com.ecommerce.util.AuditLogger;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public class ConcurrencySimulator {
    private final ProductService productService;
    private final CartService cartService;
    private final AuditLogger auditLogger;

    public ConcurrencySimulator(ProductService productService, CartService cartService, AuditLogger auditLogger) {
        this.productService = productService;
        this.cartService    = cartService;
        this.auditLogger    = auditLogger;
    }

    public void simulate(String productId, String[] userIds, int[] quantities) {
        Product p = productService.getProduct(productId);
        if (p == null) { System.out.println("  [ERROR] Product not found."); return; }

        System.out.println("\n  === Concurrency Simulation ===");
        System.out.println("  Product: " + p.getName() + " | Available Stock: " + p.getAvailableStock());

        ExecutorService executor = Executors.newFixedThreadPool(userIds.length);
        List<Future<String>> futures = new ArrayList<>();

        for (int i = 0; i < userIds.length; i++) {
            final String userId = userIds[i];
            final int qty       = quantities[i];
            futures.add(executor.submit(() -> {
                boolean success = cartService.addToCart(userId, productId, qty);
                String result = userId + " tried to add " + qty + " → " + (success ? "SUCCESS" : "FAILED");
                auditLogger.log("CONCURRENCY: " + result);
                return result;
            }));
        }

        executor.shutdown();
        try {
            executor.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("\n  Results:");
        for (Future<String> f : futures) {
            try {
                System.out.println("  → " + f.get());
            } catch (Exception e) {
                System.out.println("  → Error: " + e.getMessage());
            }
        }
        System.out.println("  Remaining available stock: " + p.getAvailableStock());
    }
}
