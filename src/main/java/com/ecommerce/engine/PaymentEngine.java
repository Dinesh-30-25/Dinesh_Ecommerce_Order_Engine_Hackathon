package com.ecommerce.engine;

import com.ecommerce.util.AuditLogger;

import java.util.Random;

public class PaymentEngine {
    private final AuditLogger auditLogger;
    private boolean failureMode = false;
    private final Random random = new Random();

    public PaymentEngine(AuditLogger auditLogger) {
        this.auditLogger = auditLogger;
    }

    public void setFailureMode(boolean failureMode) {
        this.failureMode = failureMode;
        System.out.println("  [FAILURE MODE] Payment failure mode: " + (failureMode ? "ON" : "OFF"));
    }

    public boolean isFailureModeOn() { return failureMode; }

    // Task 6 & 18: Simulate payment with random/forced failure
    public boolean processPayment(String orderId, double amount) {
        System.out.printf("  [PAYMENT] Processing ₹%.2f for order %s...%n", amount, orderId);

        boolean success;
        if (failureMode) {
            success = false; // Task 18: forced failure
        } else {
            success = random.nextInt(10) < 8; // 80% success rate
        }

        if (success) {
            auditLogger.log("PAYMENT SUCCESS: " + orderId + " amount=₹" + String.format("%.2f", amount));
            System.out.println("  [PAYMENT] ✓ Payment successful!");
        } else {
            auditLogger.log("PAYMENT FAILED: " + orderId);
            System.out.println("  [PAYMENT] ✗ Payment failed!");
        }
        return success;
    }
}
