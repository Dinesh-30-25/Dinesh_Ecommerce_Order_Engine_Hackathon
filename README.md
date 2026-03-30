# Distributed E-Commerce Order Engine

A robust, menu-driven CLI application simulating a real-world backend e-commerce system — covering 20 tasks including inventory management, multi-user carts, concurrent locking, payment simulation, transaction rollback, fraud detection, and more.

---

## Features Implemented

| # | Task | Description |
|---|------|-------------|
| 1 | Product Management | Add, view, update products; unique IDs, non-negative stock |
| 2 | Multi-User Cart | Per-user carts with add/remove/update |
| 3 | Real-Time Stock Reservation | Stock reserved on cart add, released on remove |
| 4 | Concurrency Simulation | Thread-safe locking via `ReentrantLock` per product |
| 5 | Order Placement Engine | Atomic cart → order conversion |
| 6 | Payment Simulation | Random 80% success rate; failure restores stock |
| 7 | Transaction Rollback | Any failure undoes all prior steps |
| 8 | Order State Machine | CREATED → PENDING → PAID → SHIPPED → DELIVERED / FAILED / CANCELLED |
| 9 | Discount & Coupon Engine | Bulk, quantity, and coupon discounts (SAVE10, FLAT200) |
| 10 | Inventory Alert System | Low stock display; blocks purchase at stock=0 |
| 11 | Order Management | View all, filter by state, search by ID |
| 12 | Order Cancellation Engine | Cancels order, restores stock; blocks double-cancel |
| 13 | Return & Refund System | Partial returns; updates stock and order total |
| 14 | Event-Driven System | Ordered event queue; failure halts chain |
| 15 | Reservation Expiry | Cart reservations auto-expire after 5 minutes |
| 16 | Audit Logging | Immutable, timestamped logs for every action |
| 17 | Fraud Detection | Flags rapid ordering (3 in 60s) and high-value orders |
| 18 | Failure Injection | Toggle failure mode forces payment failures |
| 19 | Idempotency Handling | Duplicate order requests blocked by idempotency key |
| 20 | Microservice Simulation | Separate service/engine classes with loose coupling |

---

## Design Approach

### Architecture (Task 20 — Microservice Simulation)
The application is split into four logical service layers:

```
com.ecommerce
├── model/          — Pure data classes (Product, Order, CartItem, Event, AuditLog)
├── service/        — Core services (ProductService, CartService, OrderService)
├── engine/         — Cross-cutting engines (Payment, Discount, Fraud, EventBus, Concurrency)
└── util/           — Shared utilities (AuditLogger)
```

Each service is loosely coupled via constructor injection — no static globals or circular dependencies.

### Concurrency (Task 4)
Each `Product` holds its own `ReentrantLock`. The `CartService.addToCart()` acquires the lock before checking and modifying the reservation, preventing race conditions without a database.

### Atomicity (Task 5 & 7)
Order placement follows a try/catch rollback pattern:
1. Validate → reserve → create → pay → deduct
2. Any failure at any step triggers release of all reservations and order cancellation.

### State Machine (Task 8)
Valid transitions are defined as a static map in `Order`. Any invalid transition silently fails with an error message, preventing illegal state jumps.

---

## Assumptions

- Currency is INR (₹)
- Discount threshold adjusted to ₹1000 (not ₹71,000) for easy testing
- Payment has an 80% success rate by default (overridable via Failure Mode)
- Reservation expiry is 5 minutes (configurable in `ReservationExpiry`)
- Fraud threshold: 3 orders/minute and orders > ₹5,000

---

## How to Run

### Prerequisites
- Java 17 or higher
- No external dependencies required

### Compile
```bash
# From the project root
find src -name "*.java" > sources.txt
javac -d out @sources.txt
```

### Run
```bash
java -cp out com.ecommerce.Main
```

### Sample Flow
```
1. Add Product → P001, Laptop, 65000, 10
2. Add to Cart → P001, qty 1
3. Place Order → payment simulated automatically
4. View Orders → see order status
5. Advance Order State → SHIPPED → DELIVERED
6. Return Product → partial return with refund
```

### Test Failure Mode
```
14. Toggle Failure Mode  ← forces payment to always fail
 7. Place Order          ← payment fails, rollback triggered
14. Toggle Failure Mode  ← turn off
```

### Test Concurrency
```
12. Simulate Concurrency
    Product: P001 (stock=10)
    3 users each trying to add 8 units → only one succeeds
```

---

## GitHub Repository

Repository name format: `<YourName>_Ecommerce_Order_Engine_Hackathon`
