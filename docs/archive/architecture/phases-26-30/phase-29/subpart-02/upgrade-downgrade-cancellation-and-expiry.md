# Module 29 — Upgrade, Downgrade, Cancellation, and Expiry Lifecycle

## 1. Executive Summary

Subscription modifications across mid-cycle upgrades, scheduled downgrades, cancellations, and expirations represent high-risk operations for data integrity and customer trust. Module 29 codifies clear, deterministic business rules for these transitions:
1. **Immediate Upgrades**: When a company upgrades mid-cycle, the new plan takes effect immediately upon payment confirmation. Entitlements are upgraded instantaneously, and Module 28 caches are flushed.
2. **Scheduled Downgrades**: Downgrades take effect at the end of the current paid billing cycle (`currentPeriodEnd`). Customers retain access to their existing tier until the cycle boundary.
3. **Cancellations**: By default, cancellations are scheduled for the end of the billing period (`CANCEL_SCHEDULED`), allowing paid access through `currentPeriodEnd`. Immediate administrative cancellation is reserved for terms-of-service violations or requested refunds.
4. **Expirations**: When a billing period ends without successful renewal, the subscription transitions to `EXPIRED`. All paid recruitment entitlements are revoked fail-closed.

---

## 2. Transition State Machine

```mermaid
stateDiagram-v2
    [*] --> TRIALING: Company Trial Started
    TRIALING --> ACTIVE: Authoritative Payment Received
    TRIALING --> EXPIRED: Trial Period Elapsed (No Card)
    
    ACTIVE --> ACTIVE: Periodic Renewal (currentPeriodEnd Advanced)
    ACTIVE --> ACTIVE: Immediate Upgrade (planId Swapped)
    ACTIVE --> ACTIVE: Scheduled Downgrade (pendingPlanId Set)
    
    ACTIVE --> CANCEL_SCHEDULED: User Requests Cancellation
    CANCEL_SCHEDULED --> ACTIVE: User Resumes Subscription Before Period End
    CANCEL_SCHEDULED --> CANCELED: currentPeriodEnd Reached
    
    ACTIVE --> PAST_DUE: Payment Failed (Grace Period Active)
    PAST_DUE --> ACTIVE: Dunning Payment Succeeded
    PAST_DUE --> EXPIRED: Grace Period Exhausted (Max Retries)
    
    ACTIVE --> CANCELED: Immediate Admin Cancellation / Full Refund
    ACTIVE --> EXPIRED: Provider Mandate Halted / Expired
```

---

## 3. Detailed Transition Invariants

### 3.1 Immediate Upgrade
- Triggered by `POST /api/v1/billing/subscriptions/{id}/upgrade` with `immediate: true` after payment capture.
- **Actions**:
  - Updates `planId = newPlanId`, `planVersionId = newVersionId`.
  - Clears any previous `pendingPlanId`, `pendingPlanVersionId`, `pendingPlanEffectiveDate`.
  - Sets `status = SubscriptionStatus.ACTIVE`.
  - Emits `SUBSCRIPTION_PLAN_CHANGED` via transactional outbox.
  - Invalidates Module 28 Redis tenant entitlement cache (`invalidateTenantCache`) and usage quota cache (`invalidateUsageCache`).
  - Logs audit entry: `discrepancyType: IMMEDIATE_UPGRADE`, `actionTaken: UPGRADE_ACTIVATED`.

### 3.2 Scheduled Downgrade
- Triggered by `POST /api/v1/billing/subscriptions/{id}/downgrade` with `endOfPeriod: true`.
- **Actions**:
  - Preserves current `planId` and existing recruitment entitlements.
  - Sets `pendingPlanId = newPlanId`, `pendingPlanVersionId = newVersionId`.
  - Sets `pendingPlanEffectiveDate = subscription.getCurrentPeriodEnd()`.
  - Keeps `status = SubscriptionStatus.ACTIVE`.
  - Logs audit entry: `discrepancyType: SCHEDULED_DOWNGRADE`, `actionTaken: DOWNGRADE_SCHEDULED`.
  - When reconciliation or cron sweeps past `pendingPlanEffectiveDate`, the pending plan becomes active, clearing pending fields.

### 3.3 Cancellation
- **Scheduled Cancellation (`immediate == false`)**:
  - Sets `status = SubscriptionStatus.CANCEL_SCHEDULED`.
  - Preserves `autoRenew = false`.
  - Preserves recruitment entitlements until `currentPeriodEnd`.
  - Emits `SUBSCRIPTION_CANCELLED` outbox event with scheduled effective date.
- **Immediate Cancellation (`immediate == true`)**:
  - Sets `status = SubscriptionStatus.CANCELED`.
  - Sets `canceledAt = LocalDateTime.now()`.
  - Sets `autoRenew = false`.
  - Immediately invalidates Module 28 Redis caches, blocking further access to paid capabilities.

### 3.4 Expiry
- Triggered by `subscription.expired` or reconciliation detecting `currentPeriodEnd < now()` without active renewal mandate.
- **Actions**:
  - Sets `status = SubscriptionStatus.EXPIRED`.
  - Sets `autoRenew = false`.
  - Emits `SUBSCRIPTION_EXPIRED` outbox event.
  - Flushes Module 28 Redis caches; tenant falls back to free tier baseline.

