package com.ecommerce.model;

import java.time.LocalDateTime;

public class Event {
    public enum Type {
        ORDER_CREATED, PAYMENT_SUCCESS, PAYMENT_FAILED,
        INVENTORY_UPDATED, ORDER_CANCELLED, ORDER_SHIPPED,
        ORDER_DELIVERED, RETURN_PROCESSED
    }

    private final Type type;
    private final String payload;
    private final LocalDateTime occurredAt;

    public Event(Type type, String payload) {
        this.type = type;
        this.payload = payload;
        this.occurredAt = LocalDateTime.now();
    }

    public Type getType()              { return type; }
    public String getPayload()         { return payload; }
    public LocalDateTime getOccurredAt() { return occurredAt; }

    @Override
    public String toString() {
        return String.format("Event[%s] %s @ %s", type, payload, occurredAt.toLocalTime());
    }
}
