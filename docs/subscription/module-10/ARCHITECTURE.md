# HirrApp Subscription Platform — Module 10 Architecture

## Coupons, Promotions & Discount Rule Engine

### 1. Executive Summary
Module 10 implements an enterprise-grade, centralized, backend-authoritative discount and promotion engine for HirrApp. The module provides complete lifecycle management for discount coupons, percentage and fixed-amount calculations, strict boundary validations, optimistic locking concurrency control on redemption ceilings, reservation workflows with idempotency protection, and multi-tenant isolation guarded by server-side identity verification.

---

### 2. Core Architectural Components

```
                          ┌─────────────────────────────────────┐
                          │       CouponCustomerController      │
                          │   (/api/v1/billing/coupons/...)     │
                          └──────────────────┬──────────────────┘
                                             │
                                             ▼
                          ┌─────────────────────────────────────┐
                          │            CouponService            │
                          │         (CouponServiceImpl)         │
                          └──────────┬──────────────┬───────────┘
                                     │              │
              ┌──────────────────────┴──────┐       │
              ▼                             ▼       ▼
┌───────────────────────────┐ ┌───────────────────────────┐ ┌───────────────────────────┐
│     DiscountCalculator    │ │    BillingOwnershipGuard  │ │   SuperAdmin Controller   │
│ (Exact BigDecimal, HALF_UP│ │ (Tenant Isolation, IDOR)  │ │ (/api/super-admin/billing)│
└───────────────────────────┘ └───────────────────────────┘ └───────────────────────────┘
              │                             │                       │
              └──────────────────────┬──────┴───────────────────────┘
                                     │
                                     ▼
                      ┌─────────────────────────────┐
                      │    Transactional Domain     │
                      │         Execution           │
                      └──────────────┬──────────────┘
                                     │
         ┌───────────────────────────┼───────────────────────────┐
         ▼                           ▼                           ▼
┌─────────────────────────┐ ┌─────────────────────────┐ ┌─────────────────────────┐
│      CouponEntity       │ │ CouponRedemptionEntity  │ │  BillingAuditLogEntity  │
│    (billing_coupons)    │ │(billing_coupon_redempt) │ │  (billing_audit_logs)   │
└─────────────────────────┘ └─────────────────────────┘ └─────────────────────────┘
```

#### A. Centralized Discount Calculator (`DiscountCalculator`)
- **Deterministic Monetary Arithmetic**: All discount calculations are executed using `BigDecimal` with explicit scale 2 and `RoundingMode.HALF_UP`. Floating-point operations (`double`, `float`) are strictly forbidden.
- **Percentage & Cap Enforcement**: Calculates percentage discounts deterministically and caps the computed deduction at `maxDiscountAmount` whenever configured.
- **Fixed-Amount Deductions & Non-Negative Floor**: Fixed-amount discounts apply directly against the eligible base purchase amount. If the discount exceeds the base price, the discount is capped at the base price such that the net payable amount is never negative (`finalAmount >= 0.00`).
- **Currency & Minimum Purchase Validation**: Fails closed if the purchase currency differs from the coupon currency, or if the order subtotal is below `minPurchaseAmount`.

#### B. Centralized Eligibility Rule Engine
- **Lifecycle Status Check**: Verifies that coupons are in `PUBLISHED` status. Draft, disabled, or expired coupons are rejected immediately.
- **Temporal Validity**: Validates effective window `[valid_from, valid_until]`.
- **Audience & Interval Matching**: Enforces strict customer segment compatibility (`INDIVIDUAL_USER` vs `COMPANY`) and billing frequency rules (`MONTHLY`, `QUARTERLY`, `SEMI_ANNUAL`, `ANNUAL`).
- **First-Time Customer Policy**: Confirms via `subscriptionRepository.countByBillingAccountId(...)` whether an account has historical subscriptions before allowing first-purchase promotions.

#### C. Concurrency & Optimistic Locking
- **Global Redemption Ceilings**: Enforced at the persistent database row level using `@Version private Long version;` on `CouponEntity`.
- **Atomic Slot Reservation**: Concurrent redemption attempts competing for remaining capacity trigger optimistic locking conflicts (`ObjectOptimisticLockingFailureException`), preventing overselling.
- **Customer Quotas**: Evaluated across active redemptions in `[RESERVED, APPLIED]` statuses to prevent duplicate concurrent exploitation.

#### D. Two-Phase Reservation & Payment Lifecycle
- **Reservation Phase (`RESERVED`)**: Generates an authoritative `redemption_key` (`RED-...`), reserves a redemption slot, and locks in the discount breakdown with an expiration timer.
- **Zero Fake Payments Rule**: Finalizing a redemption to `APPLIED` status for an order with a positive balance due requires verified third-party payment proof (`transactionId` and `invoiceId`).
- **Release Phase (`RELEASED`)**: If the checkout is canceled or abandoned, the reservation is released and the coupon's consumed count is restored.
