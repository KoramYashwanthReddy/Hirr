# HirrApp Subscription Platform — Module 03: State Machine Design

## 1. Executive Summary

Module 03 establishes a centralized, deterministic, and authoritative subscription state machine for the HirrApp enterprise platform. Previously, subscription status changes could occur directly through field mutations across multiple services, scheduled tasks, and controllers. Module 03 consolidates all subscription state management under [`SubscriptionTransitionPolicy`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/service/SubscriptionTransitionPolicy.java) and [`SubscriptionLifecycleService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/SubscriptionLifecycleService.java).

---

## 2. Supported Subscription States

The state machine manages the 9 core lifecycle states defined in [`SubscriptionStatus`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/enums/SubscriptionStatus.java):

| State | Business Meaning | Paid Access Permitted? | Billable / Auto-Renewable? | Cancellation Allowed? | Terminal? | Next Modules Acting on State |
|---|---|---|---|---|---|---|
| `INCOMPLETE` | Subscription created but pending initial payment verification or setup | No | No | Yes (Aborts order) | No | Module 12 (Checkout), Module 13 (Verification) |
| `TRIALING` | Active trial period granted to customer before paid commitment | Yes (Full/Trial tier access) | Yes (Upon conversion) | Yes | No | Module 08 (Trial Management), Module 12 (Checkout) |
| `ACTIVE` | Normal good-standing paid subscription within valid billing cycle | Yes | Yes | Yes (Immediate or Scheduled) | No | Module 17 (Renewals), Module 09 (Upgrades) |
| `CANCEL_SCHEDULED` | Active subscription scheduled to expire at the end of current paid period | Yes (Until `currentPeriodEnd`) | No (Renewal suppressed) | Yes (Revocation / Re-activation) | No | Module 17 (Suppression), Module 19 (Grace/Expiry) |
| `IN_GRACE_PERIOD` | Renewal payment failed; temporary grace window granted before suspension | Yes (Configurable grace) | Yes (Dunning retry) | Yes | No | Module 18 (Dunning & Recovery) |
| `PAST_DUE` | Renewal failed and grace period expired; dunning ongoing with restricted access | No | Yes (Recovery allowed) | Yes | No | Module 18 (Recovery), Module 19 (Auto-cancel) |
| `SUSPENDED` | Subscription administratively or security halted | No | No (Paused billing) | Yes (Admin) | No | Admin Ops, Security modules |
| `CANCELED` | Subscription terminated by customer or administrator; billing stopped | No | No | No | **Yes** | Re-order required (Module 12) |
| `EXPIRED` | Paid period lapsed without renewal or trial ended without conversion | No | No | No | **Yes** | Re-order required (Module 12) |

---

## 3. Core State Invariants

1. **Terminal State Immutability**:
   `CANCELED` and `EXPIRED` are terminal states. Any attempt to transition out of them throws [`InvalidSubscriptionTransitionException`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/exception/InvalidSubscriptionTransitionException.java). A customer must initiate a new subscription order to reactivate service.
2. **Authoritative Evidence Requirement**:
   Transitions to `ACTIVE` from `INCOMPLETE`, `IN_GRACE_PERIOD`, or `PAST_DUE` strictly require validated payment verification evidence or admin authorization.
3. **Idempotency**:
   Transitioning a subscription to its current state is a safe no-op.
4. **Access Control Symmetry**:
   Entitlements are permitted only when `SubscriptionTransitionPolicy.isEntitlementPermitted(status)` returns `true` (`ACTIVE`, `TRIALING`, `CANCEL_SCHEDULED`, and `IN_GRACE_PERIOD`).

---

## 4. State Transition Diagram

```mermaid
stateDiagram-v2
    [*] --> INCOMPLETE: Subscription Created
    INCOMPLETE --> ACTIVE: Payment Confirmed
    INCOMPLETE --> TRIALING: Trial Granted
    INCOMPLETE --> CANCELED: Order Aborted
    INCOMPLETE --> EXPIRED: Checkout Timed Out

    TRIALING --> ACTIVE: Trial Converted / Paid
    TRIALING --> CANCEL_SCHEDULED: Trial Cancellation Scheduled
    TRIALING --> CANCELED: Trial Canceled Immediately
    TRIALING --> EXPIRED: Trial Window Ended

    ACTIVE --> CANCEL_SCHEDULED: Scheduled Cancellation (End-of-Period)
    ACTIVE --> CANCELED: Immediate Cancellation / Admin
    ACTIVE --> IN_GRACE_PERIOD: Renewal Failed (Grace Window)
    ACTIVE --> PAST_DUE: Payment Failed (No Grace)
    ACTIVE --> EXPIRED: Period Ended (Non-renewing)
    ACTIVE --> SUSPENDED: Administrative Halt

    CANCEL_SCHEDULED --> ACTIVE: Revoke Cancellation / Renewed
    CANCEL_SCHEDULED --> CANCELED: Immediate Cancellation Overridden
    CANCEL_SCHEDULED --> EXPIRED: Period Reached Expiration
    CANCEL_SCHEDULED --> SUSPENDED: Administrative Halt

    IN_GRACE_PERIOD --> ACTIVE: Payment Succeeded (Recovery)
    IN_GRACE_PERIOD --> PAST_DUE: Grace Period Expired
    IN_GRACE_PERIOD --> CANCELED: Canceled during Grace
    IN_GRACE_PERIOD --> EXPIRED: Grace Exhausted (Auto-expire)
    IN_GRACE_PERIOD --> SUSPENDED: Administrative Halt

    PAST_DUE --> ACTIVE: Payment Recovered
    PAST_DUE --> CANCELED: Max Retries / Manual Cancel
    PAST_DUE --> EXPIRED: Dunning Exhausted
    PAST_DUE --> SUSPENDED: Administrative Halt

    SUSPENDED --> ACTIVE: Admin Unsuspend (Active)
    SUSPENDED --> PAST_DUE: Admin Unsuspend (Billing Delinquent)
    SUSPENDED --> CANCELED: Admin Terminate

    CANCELED --> [*]
    EXPIRED --> [*]
```
