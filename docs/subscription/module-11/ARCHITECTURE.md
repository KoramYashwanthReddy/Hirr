# Module 11 — Payment Provider Integration & Adapter Architecture

## Architectural Overview & Specification

### 1. Architectural Mission
The mission of Module 11 is to establish a decoupled, provider-agnostic payment architecture for HirrApp. Prior to Module 11, payment logic, provider SDK artifacts, and subscription lifecycle decisions were at risk of tight coupling. Module 11 introduces a clean architectural boundary separating:
1. **Subscription Domain**: Manages subscriber entitlements, billing periods, tiers, and lifecycle states.
2. **Authoritative Pricing Engine**: Computes deterministic prices and discounts (Module 05, Module 09, Module 10).
3. **Payment Provider Abstraction Layer**: Standardized provider contract, capabilities matrix, and normalized request/response records.
4. **Provider-Specific Adapters**: Encapsulated integration adapters (Razorpay production-grade adapter with Stripe/Manual multi-provider readiness).
5. **Payment Transaction Persistence**: Durable persistence in `billing_payment_transactions` with tenant account linkage, idempotency, failure classification, and optimistic locking.
6. **Payment Verification Boundary**: Strict separation between payment initiation and payment verification (SEC-01 fail-closed cryptographic signature verification).

```
+---------------------------------------------------------------------------------------------------+
|                                        CUSTOMER & ADMIN UI                                        |
|        /app/user/upgrade (Checkout Flow)           |       /app/superadmin/billing (Providers & TX) |
+----------------------------------------------------+----------------------------------------------+
                                                     |
                                                     v
+---------------------------------------------------------------------------------------------------+
|                                      REST CONTROLLER LAYER                                        |
|   CustomerCheckoutController (/api/v1/billing/checkout/*) | PaymentAdminController (/api/.../providers)  |
+----------------------------------------------------+----------------------------------------------+
                                                     |
                                                     v
+---------------------------------------------------------------------------------------------------+
|                                    PAYMENT ORCHESTRATION LAYER                                    |
|                                    PaymentOrchestrationService                                    |
|   - Multi-tenant Billing Account Resolution (BillingOwnershipGuard)                               |
|   - Authoritative Price Resolution (PricingEngineService)                                         |
|   - Two-Phase Coupon Validation & Reservation (CouponService - Module 10)                         |
|   - Idempotency & Replay Protection (PaymentTransactionRepository)                                |
|   - Zero-Cost / 100% Discount Bypassing (Zero Fake Payments)                                      |
+----------------------------------------------------+----------------------------------------------+
                                                     |
                                                     v
+---------------------------------------------------------------------------------------------------+
|                                   PAYMENT PROVIDER ADAPTER LAYER                                  |
|                                     PaymentProviderRegistry                                       |
|                                                |                                                  |
|                  +-----------------------------+-----------------------------+                    |
|                  v                                                           v                    |
|     RazorpayPaymentProviderAdapter                               Future Stripe / Other Adapters    |
|   - Capabilities Matrix                                        - Standardized Contract            |
|   - Normalized Order Creation                                  - Normalized Statuses              |
|   - HMAC SHA256 Signature Verification                         - Encapsulated SDKs                |
|   - Safe Masked Secrets                                                                           |
|   - Latency & Health Checks                                                                       |
+----------------------------------------------------+----------------------------------------------+
                                                     |
                                                     v
+---------------------------------------------------------------------------------------------------+
|                                     PERSISTENCE & AUDIT LAYER                                     |
|   billing_payment_transactions (billing_account_id, subscription_id, idempotency_key, version)   |
|   billing_subscriptions (ACTIVE, renewal dates, payment proof)                                    |
|   billing_invoices (immutable snapshots, paid status)                                             |
|   billing_audit_logs (actor email, role, action, safe summary)                                    |
+---------------------------------------------------------------------------------------------------+
```

---

### 2. Multi-Provider Readiness
The architecture uses the **Adapter Pattern** and **Registry Pattern**:
- `PaymentProviderAdapter`: Defines a strict, SDK-independent interface for order creation, status queries, signature verification, refunds, and health checks.
- `PaymentProviderRegistry`: Injects all discovered `PaymentProviderAdapter` beans, manages dynamic runtime lookup by `PaymentProviderType`, verifies that providers are active/enabled, and supports runtime default provider selection without code changes.
- `PaymentNormalizedStatus`: Unifies third-party status strings (`created`, `authorized`, `captured`, `failed`) into a single internal state model (`ORDER_PENDING`, `AUTHORIZED`, `SUCCEEDED`, `FAILED`, `REFUNDED`).
- `PaymentErrorCategory`: Normalizes provider error conditions into 11 safe categories (`INVALID_CONFIGURATION`, `AUTHENTICATION_FAILED`, `PROVIDER_UNAVAILABLE`, `RATE_LIMIT_EXCEEDED`, `TIMEOUT`, `INVALID_REQUEST`, `MALFORMED_RESPONSE`, `UNSUPPORTED_OPERATION`, `STATUS_UNKNOWN`, `PAYMENT_DECLINED`, `SIGNATURE_VERIFICATION_FAILED`).

---

### 3. Core Components Reused & Extended
- **`PaymentTransactionEntity`**: Extended with `billing_account_id`, `subscription_id`, `idempotency_key`, `failure_code`, `last_status_check_at`, and `@Version Long version`.
- **`BillingOwnershipGuard`**: Extended with `assertCanAccessTransaction(Authentication, PaymentTransactionEntity)` defending against cross-tenant IDOR attacks.
- **`PricingEngineService`**: Reused for server-authoritative price resolution.
- **`CouponService`**: Integrated for two-phase coupon validation and reservation during checkout order creation.
- **`SuperAdminBillingService`**: Reused for invoice generation and audit logging.
- **`RazorpayHelperService`**: Reused for HMAC SHA256 calculation and verification.
- **`schema.sql`**: Extended with Section 45.8 schema migration.
