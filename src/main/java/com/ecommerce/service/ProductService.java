package com.ecommerce.service;

import com.ecommerce.model.Product;
import com.ecommerce.util.AuditLogger;

import java.util.*;

public class ProductService {
    private final Map<String, Product> products = new LinkedHashMap<>();
    private final AuditLogger auditLogger;

    public ProductService(AuditLogger auditLogger) {
        this.auditLogger = auditLogger;
    }

    public boolean addProduct(String id, String name, double price, int stock) {
        if (products.containsKey(id)) {
            System.out.println("  [ERROR] Product ID already exists: " + id);
            return false;
        }
        if (stock < 0) {
            System.out.println("  [ERROR] Stock cannot be negative.");
            return false;
        }
        products.put(id, new Product(id, name, price, stock));
        auditLogger.log("Product added: " + id + " (" + name + ") stock=" + stock);
        System.out.println("  [OK] Product added: " + id);
        return true;
    }

    public boolean updateStock(String id, int newStock) {
        Product p = products.get(id);
        if (p == null) { System.out.println("  [ERROR] Product not found."); return false; }
        if (newStock < 0) { System.out.println("  [ERROR] Stock cannot be negative."); return false; }
        p.setStock(newStock);
        auditLogger.log("Stock updated for " + id + " → " + newStock);
        System.out.println("  [OK] Stock updated.");
        return true;
    }

    public void viewProducts() {
        if (products.isEmpty()) { System.out.println("  No products available."); return; }
        System.out.println("\n  " + "-".repeat(65));
        System.out.printf("  %-10s %-20s %10s %8s %8s%n",
                "ID", "Name", "Price(₹)", "Stock", "Avail.");
        System.out.println("  " + "-".repeat(65));
        products.values().forEach(p -> System.out.println("  " + p));
        System.out.println("  " + "-".repeat(65));
    }

    public Product getProduct(String id) { return products.get(id); }
    public Collection<Product> getAllProducts() { return products.values(); }

    public void showLowStock(int threshold) {
        System.out.println("\n  === Low Stock Alert (stock <= " + threshold + ") ===");
        boolean found = false;
        for (Product p : products.values()) {
            if (p.getStock() <= threshold) {
                System.out.printf("  %-10s %-20s stock=%d%n", p.getId(), p.getName(), p.getStock());
                found = true;
            }
        }
        if (!found) System.out.println("  All products are well-stocked.");
    }
}
