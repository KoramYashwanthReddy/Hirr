# MODULE 18 ARCHITECTURE

## Failed Payment, Dunning & Recovery Engine

---

## 1. Executive Summary

Module 18 implements HirrApp's enterprise-grade Failed Payment, Dunning & Recovery Engine. It is responsible for handling all failed recurring renewal charges and payment attempts, classifying them safely, enforcing configurable exponential backoff dunning policies, orchestrating atomic retries, providing self-serve customer recovery, and offering Super Admin oversight with auditable manual reconciliation:

1. **Centralized Failure Classification**: Ingests provider decline codes, internal processing errors, and network timeouts to classify into 12 normalized categories (`CONFIRMED_PAYMENT_DECLINED`, `INSUFFICIENT_FUNDS`, `PAYMENT_METHOD_EXPIRED`, `PAYMENT_METHOD_REVOKED`, `CUSTOMER_ACTION_REQUIRED`, `PROVIDER_TEMPORARY_FAILURE`, `PROVIDER_RATE_LIMITED`, `UNKNOWN_PAYMENT_OUTCOME`, `PAYMENT_VERIFICATION_FAILED`, `INTERNAL_PROCESSING_FAILURE`, `PERMANENTLY_UNRECOVERABLE`, `OTHER_PROVIDER_FAILURE`).
2. **Ambiguity Fail-Closed Invariant**: `UNKNOWN_PAYMENT_OUTCOME` is never treated as a confirmed decline or success. It transitions the recovery case to `OUTCOME_PENDING` and freezes automated charging until reconciled by provider query or administrator intervention.
3. **Durable Recovery Domain**: Recovery cases (`billing_payment_recovery_cases`) and individual attempts (`billing_payment_recovery_attempts`) persist complete state, attempt counts, execution leases, and safe diagnostic messages.
4. **Configurable Dunning Policy Engine**: Calculates bounded exponential backoff ($initialDelay \times backoffFactor^{attempt - 1}$) plus randomized jitter, enforces maximum automated attempts (default 3), 7-day grace period, and customer retry cooldowns.
5. **Atomic Lease & Concurrency Control**: Worker leases (`locked_by`, `locked_until`) and unique idempotency keys (`DUN-{ref}-att-{attempt}`) prevent concurrent charges, double billing, or race conditions between scheduled and customer-initiated retries.
6. **Entitlement & Renewal Coordination**: On verified recovery, period advancement snaps to the canonical anchor day and calls `EntitlementProvisioningService.onSubscriptionRenewed(...)` idempotently.
7. **Customer & Super Admin Portals**: Dedicated customer self-service billing alert banner and modals (`/app/user/upgrade`) and Super Admin operations console (`/app/superadmin/billing/`) with live KPIs, search filters, manual retry, reschedule, and audited reconciliation.

---

## 2. High-Level Architecture Diagram

```
       +-------------------------------------------------------------+
       | Module 17 Renewal Failure / Module 13-15 Payment Failure     |
       +-------------------------------------------------------------+
                                      |
                                      v
       +-------------------------------------------------------------+
       | PaymentFailureClassifier                                    |
       | - Maps error codes, renewal failures, and timeouts          |
       | - Produces PaymentFailureClassification                     |
       +-------------------------------------------------------------+
                                      |
                                      v
       +-------------------------------------------------------------+
       | PaymentRecoveryService (createOrUpdateRecoveryCase)         |
       | - Creates or updates billing_payment_recovery_cases         |
       | - Status: RETRY_SCHEDULED / ACTION_REQUIRED / OUTCOME_PENDING|
       | - Schedules backoff retry / sets 7-day grace period         |
       +-------------------------------------------------------------+
                                      |
                    +-----------------+-----------------+
                    |                                   |
                    v                                   v
+---------------------------------------+   +---------------------------------------+
| Background Worker / Cron Scheduler    |   | Customer Self-Service (upgrade.html)  |
| PaymentDunningScheduler (Every 15m)   |   | - View active recovery alert banner   |
| - Finds due cases (<= now, not locked)|   | - Update card / UPI token             |
| - Claims atomic worker lease (5 min)  |   | - Click "Retry Now" (15m cooldown)    |
+---------------------------------------+   +---------------------------------------+
                    |                                   |
                    +-----------------+-----------------+
                                      |
                                      v
       +-------------------------------------------------------------+
       | PaymentRecoveryService.processRecoveryAttempt               |
       | 1. Lease lock validation                                    |
       | 2. Policy & eligibility verification                        |
       | 3. Prevent charge if OUTCOME_PENDING                        |
       | 4. Execute charge via RecurringPaymentExecutionService      |
       | 5. Persist PaymentRecoveryAttemptEntity                     |
       +-------------------------------------------------------------+
                                      |
              +-----------------------+-----------------------+
              |                                               |
         [Success]                                   [Failure / Timeout]
              |                                               |
              v                                               v
+-------------------------------+             +-------------------------------+
| RECOVERED                     |             | Failure: Reschedule or        |
| - Advance subscription period |             | FINAL_FAILURE if max reached  |
| - Call EntitlementProvisioning|             | Timeout: OUTCOME_PENDING      |
| - Send email receipt          |             | (Frozen until reconciliation) |
+-------------------------------+             +-------------------------------+
```

---

## 3. Core Architectural Principles

- **No Blind Retries on Ambiguity**: A timeout or network error might have debited the customer's card. Retrying blindly would result in double charges. Ambiguous attempts are marked `OUTCOME_PENDING` and must be verified before any charge can be initiated.
- **Fail-Closed Financial Safety**: Server-authoritative contract pricing and subscription dates are always retrieved from trusted backend records, never from frontend request payloads.
- **Tenant Isolation**: Customer endpoints derive ownership strictly from the authenticated JWT principal (`user.getId()` or `user.getCompanyId()`). Any cross-tenant access attempt results in a `SecurityException` (`403 Forbidden`).
- **Resilient Lease Reclamation**: If a worker node crashes mid-charge, `reclaimAbandonedLeases()` safely releases expired locks (`locked_until < now`) so another worker can resume recovery without stranded cases.
