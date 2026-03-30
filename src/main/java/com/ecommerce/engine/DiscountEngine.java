package com.ecommerce.engine;

import com.ecommerce.model.CartItem;
import com.ecommerce.service.ProductService;

import java.util.Map;

public class DiscountEngine {
    private static final double BULK_TOTAL_THRESHOLD = 1000.0;
    private static final double BULK_TOTAL_DISCOUNT  = 0.10;
    private static final double QTY_THRESHOLD        = 3;
    private static final double QTY_DISCOUNT         = 0.05;

    private final Map<String, Double> COUPONS = Map.of(
            "SAVE10",  0.10,  // 10% off
            "FLAT200", -200.0 // flat ₹200 off (negative = flat)
    );

    public static class DiscountResult {
        public final double originalTotal;
        public final double discountAmount;
        public final double finalTotal;
        public final String description;
        public final String couponApplied;

        public DiscountResult(double orig, double disc, double final_, String desc, String coupon) {
            this.originalTotal  = orig;
            this.discountAmount = disc;
            this.finalTotal     = final_;
            this.description    = desc;
            this.couponApplied  = coupon;
        }
    }

    public DiscountResult calculate(Map<String, CartItem> cartItems,
                                    ProductService productService,
                                    String couponCode) {
        double originalTotal = 0;
        double discountRate  = 0;
        double flatDiscount  = 0;
        StringBuilder desc   = new StringBuilder();

        // Compute raw total
        for (CartItem item : cartItems.values()) {
            var p = productService.getProduct(item.getProductId());
            if (p != null) originalTotal += p.getPrice() * item.getQuantity();
        }

        // Rule 1: Total > ₹1000 → 10% off
        if (originalTotal > BULK_TOTAL_THRESHOLD) {
            discountRate += BULK_TOTAL_DISCOUNT;
            desc.append("Bulk total discount (10%) ");
        }

        // Rule 2: Any product qty > 3 → extra 5%
        for (CartItem item : cartItems.values()) {
            if (item.getQuantity() > QTY_THRESHOLD) {
                discountRate += QTY_DISCOUNT;
                desc.append("Qty>3 discount (5%) ");
                break;
            }
        }

        // Rule 3: Coupon codes (avoid stacking if already discounted > 15%)
        String appliedCoupon = null;
        if (couponCode != null && !couponCode.isBlank()) {
            couponCode = couponCode.toUpperCase().trim();
            if (COUPONS.containsKey(couponCode)) {
                double couponValue = COUPONS.get(couponCode);
                if (discountRate < 0.15) { // avoid invalid combinations
                    if (couponValue > 0) {
                        discountRate += couponValue;
                        desc.append("Coupon ").append(couponCode).append(" (").append((int)(couponValue*100)).append("%) ");
                    } else {
                        flatDiscount = Math.abs(couponValue);
                        desc.append("Coupon ").append(couponCode).append(" (₹").append(flatDiscount).append(" off) ");
                    }
                    appliedCoupon = couponCode;
                } else {
                    desc.append("[Coupon not applied: discount already >= 15%] ");
                }
            } else {
                desc.append("[Invalid coupon: ").append(couponCode).append("] ");
            }
        }

        double totalDiscount = (originalTotal * discountRate) + flatDiscount;
        double finalTotal    = Math.max(0, originalTotal - totalDiscount);

        return new DiscountResult(originalTotal, totalDiscount, finalTotal,
                desc.length() > 0 ? desc.toString().trim() : "No discounts applied",
                appliedCoupon);
    }
}
