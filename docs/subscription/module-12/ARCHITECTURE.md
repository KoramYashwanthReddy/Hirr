# Module 12 — Secure Checkout & Payment Order Orchestration Engine Architecture

## 1. Executive Summary

Module 12 delivers the trusted checkout orchestration engine for HirrApp. Positioned between the high-level subscription domain (Modules 1–10) and low-level payment provider adapters (Module 11), it manages durable checkout sessions, immutable server-authoritative pricing snapshots, coupon reservations, plan changes, proration calculations, duplicate-request prevention, expiration TTL sweeps, safe retries, and cryptographic verification gating.

---

## 2. Architectural Boundaries & Domain Separation

The checkout orchestration engine enforces strict architectural separation:

```
┌─────────────────────────────────────────────────────────────┐
│                      Customer / UI                          │
│     (upgrade.html, upgrade.js, upgrade.api.js)              │
└──────────────────────────────┬──────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────┐
│              CheckoutCustomerController                     │
│         /api/v1/billing/checkouts/...                       │
└──────────────────────────────┬──────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────┐
│             CheckoutOrchestrationService                    │
│  - Multi-Tenant Billing Account Guard (IDOR Defense)        │
│  - Authoritative Pricing Snapshot (PricingEngineService)    │
│  - Coupon Reservation / Finalization (CouponService)        │
│  - Plan Change & Proration Preview (PlanChangeService)      │
│  - Idempotency & Duplicate Purchase Protection              │
│  - Expiration Sweeper & Safe Cancellation / Retry           │
└───────────────┬─────────────────────────────┬───────────────┘
                │                             │
                ▼                             ▼
┌──────────────────────────────┐ ┌────────────────────────────┐
│   CheckoutSessionEntity      │ │   PaymentProviderAdapter   │
│ (billing_checkout_sessions)  │ │ (Razorpay Adapter / Mod 11)│
└──────────────────────────────┘ └─────────────┬──────────────┘
                                               │
                                               ▼
                                 ┌────────────────────────────┐
                                 │   PaymentTransaction       │
                                 │      (Persisted TX)        │
                                 └─────────────┬──────────────┘
                                               │
                                               ▼
                                 ┌────────────────────────────┐
                                 │   Subscription Lifecycle   │
                                 │  (Activation & Invoicing)  │
                                 └────────────────────────────┘
```

---

## 3. Core Components

### 3.1. `CheckoutSessionEntity`
Durable persistence of checkout sessions in `billing_checkout_sessions` with:
- Public reference (`checkoutReference`, e.g. `CHK-1729210000000-A1B2`)
- Multi-tenant references (`billingAccountId`, `userId`, `companyId`)
- Plan and version references (`planId`, `planVersionId`, `planCode`, `planName`, `billingInterval`)
- Authoritative financial values (`baseAmount`, `discountAmount`, `prorationAmount`, `taxAmount`, `payableAmount`, `currency`)
- Applied discount reference (`couponCode`)
- Serialized immutable pricing snapshot (`pricingSnapshotJson`)
- Payment integration references (`provider`, `providerOrderId`, `paymentTransactionId`)
- Replay protection (`idempotencyKey`)
- Temporal bounds (`expiresAt`, `confirmedAt`, `completedAt`, `cancelledAt`)
- Concurrency control (`@Version Long version = 0L;`)

### 3.2. Authoritative Pricing Snapshot (`CheckoutPricingSnapshot`)
Generated server-side during session creation. Captures exact plan prices, interval discounts, proration debits/credits, coupon adjustments, and terms hash. Prevents price tampering or discrepancies if admin modifies plans or coupons mid-checkout.

### 3.3. Payment Provider Orchestration
Delegates to Module 11's `PaymentProviderRegistry` and `PaymentProviderAdapter`. Handles zero-cost checkouts directly without creating external gateway orders.

### 3.4. Cryptographic Payment Verification (SEC-01)
Fail-closed RFC 2104 HMAC-SHA256 signature verification. Rejects untrusted browser assertions. Paid subscriptions and invoices are only issued upon verified payment proof.
