# HirrApp Module 19 — Subscription Lifecycle Architecture

## 1. Executive Summary

Module 19 implements the enterprise-grade **Cancellation, Expiry & Grace-Period Engine** for HirrApp. It provides an authoritative, resilient, and audit-compliant subscription lifecycle state machine coordinating cancellations, reversals, expiration sweeps, grace period evaluations, access provisioning via Module 16, renewal suppression via Module 17, and recovery synchronization via Module 18.

---

## 2. Canonical Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> INCOMPLETE: Checkout Initiated
    INCOMPLETE --> ACTIVE: Payment Verified
    INCOMPLETE --> TRIALING: Trial Started
    INCOMPLETE --> CANCELED: Order Abandoned

    TRIALING --> ACTIVE: Trial Conversion
    TRIALING --> CANCEL_SCHEDULED: Trial End Scheduled Cancel
    TRIALING --> CANCELED: Immediate Trial Cancel
    TRIALING --> EXPIRED: Trial Ended Without Conversion

    ACTIVE --> CANCEL_SCHEDULED: End-of-Period Cancellation Requested
    ACTIVE --> CANCELED: Immediate Cancellation / Admin Terminate
    ACTIVE --> IN_GRACE_PERIOD: Renewal Payment Failed (Grace Granted)
    ACTIVE --> PAST_DUE: Renewal Payment Failed (No Grace)
    ACTIVE --> EXPIRED: Non-Renewing Period Ended

    CANCEL_SCHEDULED --> ACTIVE: Cancellation Reversed
    CANCEL_SCHEDULED --> CANCELED: Effective Date Reached (Scheduler)

    IN_GRACE_PERIOD --> ACTIVE: Payment Recovery Succeeded
    IN_GRACE_PERIOD --> EXPIRED: Grace Period Ended (Unrecovered)
    IN_GRACE_PERIOD --> CANCELED: Immediate Cancellation by Customer/Admin

    PAST_DUE --> ACTIVE: Payment Recovery Succeeded
    PAST_DUE --> EXPIRED: Recovery Expiration (Unrecovered)
    PAST_DUE --> CANCELED: Immediate Cancellation

    EXPIRED --> [*]
    CANCELED --> [*]
```

### Core Invariants:
1. **Entitlement Authority**: `ACTIVE`, `TRIALING`, `CANCEL_SCHEDULED`, and `IN_GRACE_PERIOD` retain feature access. `CANCELED`, `EXPIRED`, and `PAST_DUE` have access restricted or deprovisioned.
2. **Auto-Renew Guard**: Any subscription entering `CANCEL_SCHEDULED` or `CANCELED` sets `autoRenew = false`. Stale renewal workers cannot invoice or charge cancelled subscriptions.
3. **No Automatic Refunds on Cancellation**: Cancellation terminates billing and/or access according to policy. Refunds remain governed by the refund engine and payment verification infrastructure.
4. **Reversal Eligibility**: Only subscriptions in `CANCEL_SCHEDULED` that have not reached `cancellationEffectiveDate` and are not in terminal states (`CANCELED`, `EXPIRED`) can be reversed.
5. **Dunning Coordination**: If an active Module 18 recovery case exists when immediate cancellation is triggered, the recovery case is immediately marked `CANCELLED` with lease locks released, preventing further payment retries.

---

## 3. High-Level Architectural Components

```
+---------------------------------------------------------------------------------+
|                                 Presentation                                    |
|   +------------------------------------+   +--------------------------------+   |
|   |  Customer Billing Portal           |   |  Super Admin Lifecycle Center  |   |
|   |  (upgrade.html / upgrade.js)       |   |  (modal-lifecycle in billing)  |   |
|   +-----------------+------------------+   +----------------+---------------+   |
+---------------------|---------------------------------------|-------------------+
                      | REST (/api/v1/billing/...)            | REST (/api/super-admin/billing/...)
+---------------------v---------------------------------------v-------------------+
|                           Application / Controller Layer                        |
|   +------------------------------------+   +--------------------------------+   |
|   | SubscriptionLifecycleCustomer-     |   | SubscriptionLifecycleAdmin-    |   |
|   | Controller                         |   | Controller                     |   |
|   +-----------------+------------------+   +----------------+---------------+   |
+---------------------|---------------------------------------|-------------------+
                      |                                       |
+---------------------v---------------------------------------v-------------------+
|                            Lifecycle Orchestration Layer                        |
|                                                                                 |
|                   SubscriptionLifecycleManagerImpl                              |
|   - requestCustomerCancellation()          - getCustomerLifecycleSummary()      |
|   - reverseCustomerCancellation()          - adminExtendGracePeriod()           |
|   - processDueScheduledCancellations()     - adminForceExpire()                 |
|   - processDueGracePeriodExpirations()     - executeLifecycleSweep()            |
|   - processDueNonRenewingExpirations()     - getMetrics()                       |
+--------+------------------+-------------------+------------------+--------------+
         |                  |                   |                  |
+--------v-------+  +-------v-------+   +-------v-------+  +-------v-------+
|  Module 16     |  |  Module 17    |   |  Module 18    |  |  Repository   |
|  Entitlements  |  |  Renewals     |   |  Dunning      |  |  & Schema     |
|  Provisioning  |  |  Suppression  |   |  Coordination |  |  PostgreSQL   |
+----------------+  +---------------+   +---------------+  +---------------+
```

---

## 4. Multi-Tenant Isolation & Ownership Security

- Every customer lifecycle request resolves tenant identity authoritatively from Spring Security principal (`SecurityContextHolder`).
- Customers can only view or cancel subscriptions belonging to their verified company (`companyId`) or user profile (`userId`).
- Cross-tenant probes or attempts to pass arbitrary subscription IDs fail with generic `ResourceNotFoundException`, preventing identifier enumeration and tenant data leakage.
