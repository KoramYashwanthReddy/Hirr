# HirrApp Subscription Platform — Module 09 Architecture

## Plan Upgrade, Downgrade & Proration Engine

### 1. Executive Summary
Module 09 implements a deterministic, financially correct subscription plan-change and proration engine for HirrApp. The engine supports authorized immediate upgrades, scheduled downgrades at renewal boundaries, same-tier crossgrades, and billing interval switches, fully integrated with Module 06 tenant ownership, Module 07 calendar schedules, and existing checkout/invoice models.

---

### 2. Core Architectural Components

```
                          ┌─────────────────────────────────────┐
                          │     SubscriptionPlanChangeController │
                          │     (/api/v1/billing/.../plan-change)│
                          └──────────────────┬──────────────────┘
                                             │
                                             ▼
                          ┌─────────────────────────────────────┐
                          │   SubscriptionPlanChangeService      │
                          │   (SubscriptionPlanChangeServiceImpl)│
                          └──────────┬──────────────┬───────────┘
                                     │              │
              ┌──────────────────────┴──────┐       │
              ▼                             ▼       ▼
┌───────────────────────────┐ ┌───────────────────────────┐ ┌───────────────────────────┐
│     ProrationCalculator   │ │    BillingOwnershipGuard  │ │    PricingEngineService   │
│ (Exact BigDecimal, HALF_UP│ │ (Tenant Isolation, IDOR)  │ │ (Authoritative Snapshot)  │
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
│PlanChangeOperationEntity│ │    SubscriptionEntity   │ │PaymentTransactionEntity │
│(billing_plan_change_ops)│ │ (billing_subscriptions) │ │     & InvoiceEntity     │
└─────────────────────────┘ └─────────────────────────┘ └─────────────────────────┘
```

#### A. ProrationCalculator (Deterministic Domain Engine)
- **Zero Floating-Point Arithmetic**: Calculates all financial amounts with `BigDecimal`, `RoundingMode.HALF_UP`, and scale 2.
- **Calendar-Aware Duration**: Calculates elapsed and remaining time in seconds across exact calendar period bounds `[currentPeriodStart, currentPeriodEnd]`, properly accounting for 28/29-day Februarys and 30/31-day months.
- **Audience & Currency Compatibility**: Strict fail-closed verification rejecting cross-audience changes (`INDIVIDUAL_USER` vs `COMPANY`) and currency mismatches.

#### B. Plan Change Operations (`PlanChangeOperationEntity`)
- Persistent audit ledger tracking all plan change requests, proration breakdowns, effective dates, provider payment links, transaction references, and completion statuses.
- Enforces idempotency via `idempotency_key` unique lookup.

#### C. Zero Fake Payments Policy (Mandatory Rule 4)
- Immediate upgrades with `netAmountDue > 0` require verified third-party payment confirmation (`providerPaymentId`).
- If missing, `PlanChangePaymentRequiredException` is thrown (HTTP 402).
- Synthetic or fabricated payment records are prohibited.

#### D. Scheduled Renewal Changes
- Scheduled changes persist `pending_plan_id`, `pending_plan_version_id`, `pending_plan_effective_date` on the subscription without prematurely altering active plan entitlements.
- At renewal boundary, `applyScheduledPlanChange` activates the pending plan cleanly.
