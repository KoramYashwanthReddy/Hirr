# Module 36: Subscription Database Integrity & Concurrency Control Engine
## Architecture & Technical Specification

### 1. Architectural Overview

Module 36 provides an enterprise-grade database integrity and concurrency control infrastructure for HirrApp's subscription and billing platform. It eliminates race conditions, prevents duplicate financial transactions, guarantees seat capacity limits, eliminates stale-read lost updates, and surfaces real-time conflict metrics to system administrators.

```
+---------------------------------------------------------------------------------------+
|                                    HTTP Client Layer                                  |
|   (Customer Checkout, Subscription Management, Super Admin Billing, Webhook Ingestion) |
+-------------------------------------------+-------------------------------------------+
                                            |
                                            v
+---------------------------------------------------------------------------------------+
|                              Global Exception Handler                                 |
|   • ObjectOptimisticLockingFailureException -> HTTP 409 Conflict (Sanitized)          |
|   • CannotAcquireLockException              -> HTTP 409 Conflict (Sanitized)          |
|   • DataIntegrityViolationException         -> HTTP 409 Conflict (Sanitized)          |
+-------------------------------------------+-------------------------------------------+
                                            |
                                            v
+---------------------------------------------------------------------------------------+
|                    SubscriptionConcurrencyService (Module 36 Engine)                  |
|   • executeConcurrencySafeRenewal()       [PESSIMISTIC_WRITE Lock on Subscription]     |
|   • executeConcurrencySafeRefund()        [PESSIMISTIC_WRITE Lock on Payment Tx]       |
|   • executeOptimisticSubscriptionUpdate() [Optimistic @Version with Exponential Retry]|
|   • executeConcurrencySafeSeatAllocation()[PESSIMISTIC_WRITE Lock on Seat Policy]      |
+--------------------+--------------------------------------+---------------------------+
                     |                                      |
                     v                                      v
+------------------------------------+     +--------------------------------------------+
|    ConcurrencyConflictRegistry     |     |          Authoritative Storage             |
|   • Atomic Conflict Metrics        |     |   PostgreSQL Relational Engine:            |
|   • 50-Event Circular Audit Buffer |     |   • billing_subscriptions (@Version)       |
|   • Diagnostics REST Endpoints     |     |   • billing_payment_transactions (Pessim.) |
+------------------------------------+     |   • billing_refunds (sum check constraint) |
                                           |   • company_seat_policies (Pessim. lock)   |
                                           |   • Schema Section 76 Check Constraints    |
                                           +--------------------------------------------+
```

### 2. Core Architectural Principles

1. **Database as the Sole Source of Invariant Truth**:
   - Application-layer checks are always paired with database-enforced constraints (`CHECK`, `UNIQUE`, foreign keys).
   - Redis distributed caching or locks are never substituted for authoritative ACID database constraints.

2. **Decoupled Locking and Network I/O**:
   - Short critical sections: locks (`PESSIMISTIC_WRITE`) are held strictly for local entity verification and row state mutation.
   - Long-running network I/O (Razorpay payment capture, email dispatch, webhook callbacks) is executed outside database lock blocks.

3. **Multi-Tiered Concurrency Isolation**:
   - **Optimistic Locking (`@Version`)**: Applied to entities subject to concurrent collaborative edits (Subscriptions, Contracts, Exceptions). Conflicts trigger safe exponential backoff retries.
   - **Pessimistic Write Locking (`FOR UPDATE`)**: Applied to high-velocity financial gates where double execution causes irreversible loss (Renewal period advancement, cumulative refund limits, seat over-allocation).

4. **Zero-Leak Error Sanitization**:
   - Database constraint violations, deadlock exceptions, and lock timeouts are intercepted globally by `GlobalExceptionHandler`.
   - Internal table structures, column names, and SQL statements are stripped; clients receive uniform, actionable HTTP 409 responses with standard `ErrorCode` constants.
