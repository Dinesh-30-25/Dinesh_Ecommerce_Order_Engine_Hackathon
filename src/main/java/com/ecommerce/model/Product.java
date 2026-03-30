package com.ecommerce.model;

import java.util.concurrent.locks.ReentrantLock;

public class Product {
    private final String id;
    private String name;
    private double price;
    private int stock;
    private int reservedStock;
    private final ReentrantLock lock = new ReentrantLock();

    public Product(String id, String name, double price, int stock) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.stock = stock;
        this.reservedStock = 0;
    }

    public ReentrantLock getLock() { return lock; }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    public int getStock() { return stock; }
    public int getReservedStock() { return reservedStock; }
    public int getAvailableStock() { return stock - reservedStock; }

    public boolean reserve(int qty) {
        if (getAvailableStock() >= qty) {
            reservedStock += qty;
            return true;
        }
        return false;
    }

    public void release(int qty) {
        reservedStock = Math.max(0, reservedStock - qty);
    }

    public void deductStock(int qty) {
        stock = Math.max(0, stock - qty);
        release(qty);
    }

    public void addStock(int qty) {
        stock += qty;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    @Override
    public String toString() {
        return String.format("%-10s %-20s %10.2f %8d %8d",
                id, name, price, stock, getAvailableStock());
    }
}
