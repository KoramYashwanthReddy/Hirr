# MODULE 17 ARCHITECTURE

## Automated Renewal & Recurring Payment Engine

---

## 1. Executive Summary

Module 17 provides HirrApp's enterprise-grade automated subscription renewal pipeline. It bridges scheduled subscription periods, server-authoritative pricing, recurring payment processing, cryptographic verification, and lifecycle finalization:
1. **Durable Renewal Tracking**: Each billing period renewal occurrence has an immutable business reference (`renewal_occurrence_ref`), persisted in `billing_subscription_renewals` and guarded by database unique constraints.
2. **Centralized Eligibility & Drift Elimination**: Subscriptions are evaluated using calendar-aware anchor-day preservation and month-end snapping (Module 07), preventing cumulative date drift.
3. **Fail-Closed Consent & Verification**: Recurring charges require active customer consent (`recurringConsentStatus != 'REVOKED'`). Payments are cryptographically verified before any subscription period or entitlement is extended.
4. **Idempotency & Concurrency Protection**: Multi-worker leases and unique occurrence keys prevent duplicate scheduler runs or concurrent workers from charging a customer twice.
5. **Reconciliation & Grace Periods**: Ambiguous provider outcomes transition to `OUTCOME_UNKNOWN` / `RECONCILIATION_REQUIRED` (fail-closed), while genuine declines enter bounded grace periods (`IN_GRACE_PERIOD`) with customer alerts.

---

## 2. High-Level Architecture Diagram

```
       +-------------------------------------------------------+
       | SubscriptionRenewalScheduler (Daily 01:00 AM / Cron)   |
       +-------------------------------------------------------+
                                  |
                                  v
       +-------------------------------------------------------+
       | SubscriptionRenewalService                            |
       | - Reclaim Stale Leases (reclaimAbandonedLeases)       |
       | - Query Due Subscriptions (findDueRenewals)           |
       +-------------------------------------------------------+
                                  |
                 +----------------+----------------+
                 |                                 |
                 v                                 v
+---------------------------------+  +---------------------------------+
| RenewalEligibilityService       |  | RenewalPricingService           |
| - Check autoRenew == true       |  | - Purchased Plan / Version JSON |
| - Check period end vs asOf      |  | - Grandfathered Contract Price  |
| - Scheduled Plan Change check   |  | - Immutable Pricing Snapshot    |
| - Cancelled / Non-renewing test |  +---------------------------------+
+---------------------------------+
                 |
                 v
+----------------------------------------------------------------------+
| Claim / Create Renewal Occurrence Entity                             |
| - Occurrence Ref: "REN-{subId}-{periodStart}-{periodEnd}"           |
| - Guarded by PostgreSQL uq_sub_renewal_occurrence                    |
| - Status: PROCESSING (Locked by worker for lease duration)           |
+----------------------------------------------------------------------+
                                  |
                                  v
+----------------------------------------------------------------------+
| RecurringPaymentExecutionService                                     |
| - Validate Mandate / Token / Consent Status                          |
| - Provider Idempotency: "REN-{ref}-att-{attemptCount}"              |
| - Execute Recurring Charge via PaymentProviderAdapter (Razorpay)    |
+----------------------------------------------------------------------+
                                  |
         +------------------------+------------------------+
         |                                                 |
     [Success]                                      [Failure / Timeout]
         |                                                 |
         v                                                 v
+----------------------------------+       +----------------------------------+
| Trusted Verification (Mod 13)    |       | Timeout: OUTCOME_UNKNOWN         |
| - Status: SUCCEEDED              |       | - Flag: RECONCILIATION_REQUIRED  |
| - VERIFIED_SUCCESS               |       | Decline: FAILED_RETRYABLE        |
+----------------------------------+       | - Enter IN_GRACE_PERIOD          |
         |                                 | - Bounded Retries (Max 3)        |
         v                                 +----------------------------------+
+----------------------------------------------------------------------+
| Lifecycle Finalization                                               |
| - Advance Period: currentPeriodStart, currentPeriodEnd, nextBilling  |
| - Apply Scheduled Plan Change (if pending)                           |
| - Extend Entitlements via Module 16 (onSubscriptionRenewed)          |
| - Generate / Update Tax Invoice                                      |
| - Dispatch Renewal Notification                                      |
| - Mark Renewal Status: COMPLETED                                     |
+----------------------------------------------------------------------+
```

---

## 3. Core Domain Components

### 3.1 SubscriptionRenewalService
- Central coordinator processing due renewals in bounded batches.
- Implements atomic locking (`lockedBy`, `lockedUntil`) to prevent concurrent workers from processing the same renewal occurrence.
- Provides Super Admin manual inspection, re-try, and reconciliation facilities.

### 3.2 RenewalEligibilityService
- Validates that a subscription is genuinely active and due for renewal.
- Handles scheduled cancellations (`CANCEL_SCHEDULED`) and non-renewing subscriptions (`autoRenew == false`) by cleanly transitioning them to `EXPIRED` at period end without charging.
- Detects scheduled upgrades or downgrades effective at renewal and routes them to the target plan.

### 3.3 RenewalPricingService
- Computes server-authoritative renewal pricing using the applicable plan version or plan price.
- Preserves grandfathered or contract prices where applicable.
- Generates an immutable pricing snapshot JSON stored directly on the renewal record.

### 3.4 RecurringPaymentExecutionService
- Checks recurring authorization and mandate status.
- Invokes the configured provider adapter with stable provider idempotency keys.
- Categorizes outcomes into clean terminal, retryable, or ambiguous states.
