package com.ecommerce.model;

import java.time.LocalDateTime;
import java.util.*;

public class Order {
    public enum State {
        CREATED, PENDING_PAYMENT, PAID, SHIPPED, DELIVERED, FAILED, CANCELLED
    }

    private static final Map<State, Set<State>> VALID_TRANSITIONS = new HashMap<>();
    static {
        VALID_TRANSITIONS.put(State.CREATED,          EnumSet.of(State.PENDING_PAYMENT, State.CANCELLED));
        VALID_TRANSITIONS.put(State.PENDING_PAYMENT,  EnumSet.of(State.PAID, State.FAILED, State.CANCELLED));
        VALID_TRANSITIONS.put(State.PAID,             EnumSet.of(State.SHIPPED, State.CANCELLED));
        VALID_TRANSITIONS.put(State.SHIPPED,          EnumSet.of(State.DELIVERED));
        VALID_TRANSITIONS.put(State.DELIVERED,        EnumSet.noneOf(State.class));
        VALID_TRANSITIONS.put(State.FAILED,           EnumSet.noneOf(State.class));
        VALID_TRANSITIONS.put(State.CANCELLED,        EnumSet.noneOf(State.class));
    }

    private final String orderId;
    private final String userId;
    private final Map<String, Integer> items;       // productId -> qty
    private final Map<String, Double> itemPrices;   // productId -> price at time of order
    private double originalTotal;
    private double finalTotal;
    private double discount;
    private String couponApplied;
    private State state;
    private final LocalDateTime createdAt;
    private final Map<String, Integer> returnedItems = new HashMap<>();
    private boolean flaggedFraud = false;
    private String idempotencyKey;

    public Order(String orderId, String userId, Map<String, Integer> items,
                 Map<String, Double> itemPrices, double originalTotal,
                 double finalTotal, double discount, String couponApplied) {
        this.orderId = orderId;
        this.userId = userId;
        this.items = new LinkedHashMap<>(items);
        this.itemPrices = new LinkedHashMap<>(itemPrices);
        this.originalTotal = originalTotal;
        this.finalTotal = finalTotal;
        this.discount = discount;
        this.couponApplied = couponApplied;
        this.state = State.CREATED;
        this.createdAt = LocalDateTime.now();
    }

    public boolean transition(State newState) {
        Set<State> allowed = VALID_TRANSITIONS.getOrDefault(state, EnumSet.noneOf(State.class));
        if (allowed.contains(newState)) {
            this.state = newState;
            return true;
        }
        return false;
    }

    // Getters
    public String getOrderId()          { return orderId; }
    public String getUserId()           { return userId; }
    public Map<String, Integer> getItems() { return items; }
    public Map<String, Double> getItemPrices() { return itemPrices; }
    public double getOriginalTotal()    { return originalTotal; }
    public double getFinalTotal()       { return finalTotal; }
    public void setFinalTotal(double t) { this.finalTotal = t; }
    public double getDiscount()         { return discount; }
    public String getCouponApplied()    { return couponApplied; }
    public State getState()             { return state; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Map<String, Integer> getReturnedItems() { return returnedItems; }
    public boolean isFlaggedFraud()     { return flaggedFraud; }
    public void setFlaggedFraud(boolean f) { this.flaggedFraud = f; }
    public String getIdempotencyKey()   { return idempotencyKey; }
    public void setIdempotencyKey(String k) { this.idempotencyKey = k; }

    public void addReturn(String productId, int qty) {
        returnedItems.merge(productId, qty, Integer::sum);
    }

    @Override
    public String toString() {
        return String.format("Order[%s] User:%s Total:%.2f State:%s Created:%s%s",
                orderId, userId, finalTotal, state, createdAt.toLocalTime(),
                flaggedFraud ? " [FRAUD FLAG]" : "");
    }
}
