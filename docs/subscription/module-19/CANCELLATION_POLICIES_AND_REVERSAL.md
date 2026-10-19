# HirrApp Module 19 — Cancellation Policies & Reversal Engine

## 1. Overview

HirrApp supports two primary cancellation execution modes:
1. **End-of-Period Scheduled Cancellation** (Default & Recommended for self-service customers)
2. **Immediate Cancellation** (Explicitly chosen by customer or enforced by Super Admin)

In addition, it provides a safe, audit-logged **Cancellation Reversal** workflow that allows customers to undo an end-of-period cancellation before the effective date.

---

## 2. Cancellation Policies

### Policy A: End-of-Period Cancellation (`CancellationType.END_OF_PERIOD`)
- **Use Case**: Customer cancels their subscription but wants to use the remaining paid days.
- **Preconditions**:
  - Subscription must be in `ACTIVE`, `IN_GRACE_PERIOD`, or `TRIALING`.
  - Requester must own the subscription (verified company or user).
- **Execution**:
  - `status` transitions to `CANCEL_SCHEDULED`.
  - `autoRenew` is set to `false` (halts future recurring billing charges).
  - `cancellationEffectiveDate` is set to `currentPeriodEnd`.
  - `scheduledCancellationAt` is set to current timestamp.
  - Reason category and feedback are recorded.
  - `SubscriptionCancellationEntity` is persisted with status `SCHEDULED`.
  - `SubscriptionLifecycleEventEntity` is created with `CANCELLATION_REQUESTED`.
  - Customer notification sent via `BillingNotificationService.sendCancellationScheduledNotification`.
- **Entitlement Impact**:
  - Entitlements remain **ACTIVE**. `SubscriptionTransitionPolicy.isEntitled(CANCEL_SCHEDULED)` evaluates to `true`.
  - Access is not revoked prematurely.

---

### Policy B: Immediate Cancellation (`CancellationType.IMMEDIATE`)
- **Use Case**: Customer terminates service immediately or Super Admin revokes service.
- **Preconditions**:
  - Subscription cannot be in a terminal state (`CANCELED`, `EXPIRED`).
- **Execution**:
  - `status` transitions to `CANCELED`.
  - `autoRenew` is set to `false`.
  - `canceledAt` set to current timestamp.
  - `SubscriptionCancellationEntity` is persisted with status `COMPLETED`.
  - `SubscriptionLifecycleEventEntity` is created with `IMMEDIATE_CANCELLATION`.
  - `entitlementProvisioningService.onSubscriptionCancelled(sub, true)` is called immediately:
    - Entitlements in `billing_subscription_entitlements` are deprovisioned.
    - Redis cached permissions are invalidated.
  - Any open Module 18 `PaymentRecoveryCaseEntity` for this subscription is transitioned to `RecoveryStatus.CANCELLED`, lease lock is cleared, and dunning retries are terminated.
  - Customer notification sent via `BillingNotificationService.sendCancellationImmediateNotification`.

---

## 3. Cancellation Reversal Workflow

### Eligibility Criteria
- Subscription must currently be in `CANCEL_SCHEDULED` status.
- Reversal request must arrive before `cancellationEffectiveDate`.
- Subscription has not been transitioned to terminal state.
- Billing account and tenant verification passes.

### State Transitions upon Reversal:
1. `status` transitions from `CANCEL_SCHEDULED` -> `ACTIVE`.
2. `autoRenew` is restored to `true`.
3. `scheduledCancellationAt`, `cancellationEffectiveDate`, and cancellation reasons are reset to `null`.
4. Active `SubscriptionCancellationEntity` status is updated from `SCHEDULED` -> `REVOKED` with `revokedAt` and `revokedBy` timestamps.
5. Lifecycle event `CANCELLATION_REVOKED` is appended to the audit trail.
6. Entitlements are verified via `entitlementProvisioningService.onSubscriptionActivated(sub, "CANCELLATION_REVOKED")`.
7. Renewal scheduler in Module 17 re-indexes the subscription for upcoming cycle billing.
