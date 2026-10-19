# Module 49: Payment Recovery Workflow & State Machine Architecture

## 1. Overview & Architectural Boundaries

HirrApp Module 49 delivers an enterprise-grade, customer-facing Payment Failure, Retry & Recovery Experience integrated directly with the canonical dunning engine (`PaymentRecoveryService`, `DunningPolicyService`, `PaymentFailureClassifier`), subscription lifecycle engine (`SubscriptionLifecycleManager`), payment provider adapters (`PaymentProviderAdapter`), and tenant security guard (`BillingOwnershipGuard`).

The architecture ensures that financial safety, distributed idempotency, and multi-tenant authorization remain backend-authoritative. The client application renders persisted, verified states rather than speculative transitions.

```mermaid
graph TD
    A[Payment Failure Detected] --> B[Failure Classifier]
    B --> C{Failure Category}
    C -->|Decline / Insufficient Funds| D[Open / Retry Scheduled]
    C -->|Card Expired / Revoked| E[Action Required]
    C -->|Network / Provider Timeout| F[Outcome Pending]
    
    D --> G[Customer Retry / Scheduled Job]
    E --> H[Customer Updates Payment Method]
    F --> I[Check Status / Reconcile]
    
    H --> G
    G --> J{Provider Execution}
    J -->|Verified Success| K[RECOVERED: Advance Billing Period & Provision Entitlements]
    J -->|Timeout / Unknown| F
    J -->|Decline & Retries Left| D
    J -->|Decline & Retries Exhausted| L[FINAL_FAILURE: Mark Past Due]
    
    I -->|Reconciled Paid| K
    I -->|Reconciled Declined| D
    I -->|Still Pending| F
```

---

## 2. Recovery Case State Machine

The recovery lifecycle is governed by canonical statuses in `RecoveryStatus`:

| State | Customer Experience | Retry Permitted | Transition Conditions |
|---|---|---|---|
| `OPEN` | Payment issue detected; grace period active | Yes (if cooldown elapsed) | Case initiated after initial renewal failure |
| `RETRY_SCHEDULED` | Background recovery scheduled with backoff & jitter | Yes (if cooldown elapsed) | Automated retry planned |
| `PROCESSING` | Distributed lock acquired; transaction in-flight | No (in-progress lock) | Worker or customer thread processing attempt |
| `ACTION_REQUIRED` | Card expired, revoked, or requires 3DS / authentication | After method update | Explicit customer action required |
| `OUTCOME_PENDING` | Provider timeout; status confirmation underway | No (blind retry prohibited) | Network timeout before authoritative response |
| `GRACE_PERIOD` | Full access preserved while customer resolves payment | Yes (if eligible) | Explicit grace period window |
| `RECOVERED` | Payment verified; period advanced; entitlements provisioned | No (terminal success) | Cryptographically verified charge or reconciliation |
| `FINAL_FAILURE` | Retries exhausted; past due; manual reactivation needed | Method update only | Max attempts reached or deadline passed |
| `CANCELLED` | Case closed without recovery | No (terminal) | Subscription cancelled or administrative override |
| `RESOLVED` | Manually reconciled by administrator | No (terminal) | Administrative credit or manual settlement |

---

## 3. Safe Unknown-Outcome Handling (Scenario B)

A fundamental financial safety rule in HirrApp is that **a timeout or network failure does not prove payment failure**.

1. When a provider request times out, HirrApp records `RecoveryStatus.OUTCOME_PENDING` and failure category `UNKNOWN_PAYMENT_OUTCOME`.
2. Immediate blind retries are strictly prohibited (`dunningPolicyService.isCustomerRetryAllowed()` returns `false`).
3. The customer UI displays a clear "Payment Confirmation Pending" banner with a "Check Status With Bank" action (`POST /api/v1/billing/recovery/cases/{id}/check-status`).
4. The backend queries `PaymentProviderAdapter.getPaymentStatus(orderId, paymentId)`.
5. If the charge cleared, the case is safely reconciled to `RECOVERED` and subscription periods are advanced **without creating a second charge**.
6. If the charge was definitively declined, retry eligibility is recalculated.

---

## 4. Cooldown & Anti-Spam Rate Limiting (Scenario C)

To prevent customer frustration and card network rate-limiting/penalties:
- Customer manual retries enforce a 15-minute cooldown between attempts (`dunning_customer_retry_rate_limit_minutes`).
- Consecutive clicks and concurrent double-submissions are debounced on the UI and blocked via distributed idempotency keys and database version checks.
- If a customer needs to retry immediately before the cooldown elapses, they can provide a new card/mandate token via `POST /api/v1/billing/recovery/cases/{id}/payment-method`.
