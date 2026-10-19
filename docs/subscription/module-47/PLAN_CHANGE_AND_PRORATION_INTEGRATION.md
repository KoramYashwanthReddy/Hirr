# HirrApp Module 47: Plan Change and Proration Integration

## 1. Overview

Module 47 integrates with **Module 09 (Plan Upgrade, Downgrade & Proration)** and **Module 05 (Pricing Engine)** to deliver a mathematically sound, server-authoritative plan transition workflow for customers.

All financial calculations (proration credits, prorated charges, net immediate charge, taxes, and new recurring prices) are calculated strictly by `ProrationCalculator` and `SubscriptionPlanChangeService` on the server. The UI never calculates money.

---

## 2. Plan Change Flow

```
+---------------+              +--------------------------------+              +--------------------------------+
| Customer / UI |              | SubscriptionPlanChangeEndpoint |              | SubscriptionPlanChangeService  |
+---------------+              +--------------------------------+              +--------------------------------+
       |                                       |                                               |
       | 1. GET eligible-plans                 |                                               |
       |-------------------------------------->|                                               |
       |                                       | Fetch published plans for audience            |
       |                                       | Classify: UPGRADE / DOWNGRADE                 |
       | <-------------------------------------|                                               |
       | 2. Select Plan & Request Preview      |                                               |
       |-------------------------------------->| POST /plan-change/preview                     |
       |                                       |---------------------------------------------->|
       |                                       |                                               | Compute days used/remaining
       |                                       |                                               | Calculate credit & debit
       |                                       |                                               | Determine timing:
       |                                       |                                               |  - UPGRADE: IMMEDIATE
       |                                       |                                               |  - DOWNGRADE: SCHEDULED_AT_RENEWAL
       |                                       |<----------------------------------------------|
       | <-------------------------------------| Returns PlanChangePreviewDto                  |
       | 3. Explicit User Confirmation         |                                               |
       |    (With Idempotency-Key header)      |                                               |
       |-------------------------------------->| POST /plan-change/confirm                     |
       |                                       |---------------------------------------------->|
       |                                       |                                               | Check idempotency key cache
       |                                       |                                               | Revalidate subscription status
       |                                       |                                               | Apply state transition
       |                                       |                                               | Generate invoice if net > 0
       |                                       |                                               | Invalidate cache & entitlements
       |                                       |<----------------------------------------------|
       | <-------------------------------------| Returns PlanChangeConfirmationDto             |
       | 4. Refresh Summary & UI               |                                               |
```

---

## 3. Proration Rules & Policies

1. **Immediate Upgrades**:
   - `timing`: `IMMEDIATE`
   - Unused value from current period is credited against target plan cost.
   - Net payable amount is charged immediately and an invoice is generated.
   - Subscription's `planId`, `currentPrice`, and entitlement limits are updated immediately.
2. **Scheduled Downgrades**:
   - `timing`: `SCHEDULED_AT_RENEWAL`
   - Effective date is set to `currentPeriodEnd`.
   - No immediate charge or refund is issued.
   - Subscription records `pendingPlanId` and `pendingPlanEffectiveDate`.
   - Customer retains full access and quota of the higher tier until period end.
3. **Idempotency Protection**:
   - Each confirmation request includes a unique `Idempotency-Key`.
   - If a duplicate request is received, the service detects the key and returns the cached result without duplicate billing or double plan-change executions.
