# RENEWAL OCCURRENCE & DOMAIN MODEL

## Module 17 — HirrApp Subscription Platform

---

## 1. Domain Entities & Occurrence Identity

### 1.1 Occurrence Reference Identity
Each billing-period renewal occurrence is identified by an immutable reference string:
```
REN-{subscriptionId}-{periodStartLocalDate}-{periodEndLocalDate}
```
Example: `REN-801-2026-10-17-2026-11-15`

### 1.2 Uniqueness Guarantee
Enforced by PostgreSQL unique constraints in `billing_subscription_renewals`:
1. `CONSTRAINT uq_sub_renewal_occurrence UNIQUE (subscription_id, period_start, period_end)`
2. `CONSTRAINT uq_renewal_occurrence_ref UNIQUE (renewal_occurrence_ref)`

This guarantees database-level prevention of duplicate renewal records for the same subscription period.

---

## 2. Renewal Status State Machine

```
                      +-------------------+
                      |     SCHEDULED     |
                      +-------------------+
                                |
                        (Worker Claims)
                                v
                      +-------------------+
                      |    PROCESSING     | <------+
                      +-------------------+        |
                        /        |        \        | (Retry Allowed)
                       /         |         \       |
             (Success)/ (Consent |          \(Fail)|
                     /   Revoked)|           \     |
                    v            v            v    |
          +-----------+  +-------------+  +------------------+
          | COMPLETED |  | PAYMENT_REQ |  | FAILED_RETRYABLE |
          +-----------+  +-------------+  +------------------+
                               |                   |
                               | (Attempts >= 3)   | (Attempts >= 3)
                               v                   v
                        +----------------------------+
                        |        FAILED_FINAL        |
                        +----------------------------+
                                       ^
                                       |
                        +----------------------------+
                        |      OUTCOME_UNKNOWN       |
                        | (RECONCILIATION_REQUIRED)  |
                        +----------------------------+
                                       |
                               (Super Admin Reconciles)
```

### State Definitions:
- `SCHEDULED`: Registered for future processing by scheduler.
- `PROCESSING`: Claimed by an active worker under a durable lease (`lockedUntil`).
- `COMPLETED`: Payment verified, period advanced, entitlements extended, and invoice generated.
- `FAILED_RETRYABLE`: Payment declined; scheduled for exponential retry (within max attempts).
- `PAYMENT_REQUIRED`: Customer consent revoked or mandate missing; customer intervention required.
- `OUTCOME_UNKNOWN`: Provider timed out; requires manual Super Admin reconciliation before any recharging.
- `RECONCILIATION_REQUIRED`: Flagged for administrative investigation.
- `CANCELLED`: Subscription cancelled before scheduled renewal.
- `FAILED_FINAL`: Retry exhaustion or permanent terminal decline.
