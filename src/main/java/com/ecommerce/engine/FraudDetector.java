package com.ecommerce.engine;

import com.ecommerce.util.AuditLogger;

import java.time.LocalDateTime;
import java.util.*;

public class FraudDetector {
    private static final int    ORDER_RATE_LIMIT   = 3;
    private static final long   WINDOW_SECONDS     = 60;
    private static final double HIGH_VALUE_THRESHOLD = 5000.0;

    private final Map<String, List<LocalDateTime>> userOrderTimes = new HashMap<>();
    private final AuditLogger auditLogger;

    public FraudDetector(AuditLogger auditLogger) {
        this.auditLogger = auditLogger;
    }

    public boolean checkFraud(String userId, double orderAmount) {
        boolean flagged = false;

        // Rule 1: 3 orders in 1 minute
        List<LocalDateTime> times = userOrderTimes.computeIfAbsent(userId, k -> new ArrayList<>());
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(WINDOW_SECONDS);
        times.removeIf(t -> t.isBefore(cutoff));
        times.add(LocalDateTime.now());

        if (times.size() >= ORDER_RATE_LIMIT) {
            System.out.println("  [FRAUD] ⚠ User " + userId + " placed " + times.size() + " orders in 60s!");
            auditLogger.log("FRAUD FLAG: " + userId + " rapid ordering (" + times.size() + " in 60s)");
            flagged = true;
        }

        // Rule 2: High-value order
        if (orderAmount > HIGH_VALUE_THRESHOLD) {
            System.out.printf("  [FRAUD] ⚠ High-value order: ₹%.2f for user %s%n", orderAmount, userId);
            auditLogger.log("FRAUD FLAG: " + userId + " high-value order ₹" + String.format("%.2f", orderAmount));
            flagged = true;
        }

        return flagged;
    }

    public void recordOrder(String userId) {
        userOrderTimes.computeIfAbsent(userId, k -> new ArrayList<>()).add(LocalDateTime.now());
    }
}
