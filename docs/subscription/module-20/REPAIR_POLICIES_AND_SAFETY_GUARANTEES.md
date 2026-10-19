# Module 20 — Safe Automated Repair Policies & Financial Safety Guarantees

## 1. Core Principles of Automatic Repair

Automatic repair in Module 20 is strictly governed by the following safety policies:

1. **Separation of Detection and Repair**:
   - Detection only surfaces discrepancies and persists evidence.
   - A reconciliation run marked with `isDryRun = true` NEVER modifies business records, financial states, or subscription lifecycles.
2. **Authority Verification**:
   - Automatic repair is only eligible (`autoRepairEligible = true`) when the authoritative state is unequivocally determined from existing immutable records or trusted provider server responses.
3. **Idempotency Guarantee**:
   - Every repair workflow is idempotent. Re-executing repair on an already resolved discrepancy produces zero additional side effects.
4. **Preservation of Audit Trails**:
   - Historical discrepancy records are permanently preserved. Status transitions from `DETECTED` to `RESOLVED` or `MANUAL_REVIEW_REQUIRED` are recorded with timestamps, actor IDs, and resolution notes.

---

## 2. Inviolable Financial Safety Invariants

| Invariant | Enforcement Mechanism |
| :--- | :--- |
| **Never initiate a new charge to resolve uncertainty** | The repair engine contains zero code paths that trigger charge authorization or order payment creation. Stalled payments remain in review or query gateway status only. |
| **Never mark unverified payments as successful** | A transaction lacking cryptographic signature or provider transaction ID is marked `CRITICAL` + `MANUAL_REVIEW_REQUIRED` with `autoRepairEligible = false`. |
| **Never treat network timeouts as failure** | Timeouts or unreachable payment provider endpoints retain the transaction in `PROCESSING` / `INVESTIGATING`. Only definitive `FAILED` responses from the provider adapter update local state to `FAILED`. |
| **Never rewrite issued invoices** | Existing invoice totals, tax breakdowns, and immutable snapshots are strictly read-only. Missing invoices are synthesized from stored verified transaction amounts only. |
| **Never fabricate provider refunds** | Gateway refunds are never simulated; refund reconciliation relies strictly on verified webhook events and provider lookup. |

---

## 3. Repair Execution Rules

### 3.1 Verified Payment with Stale Subscription (`RULE_PAYMENT_SUCCEEDED_SUBSCRIPTION_STALE`)
* **Action**: Invokes `SubscriptionActivationService.activateSubscription(subscriptionId, orderId)`.
* **Side Effects**: Sets subscription status to `ACTIVE`, aligns paid-through dates, re-evaluates and provisions plan entitlements idempotently, and updates discrepancy status to `RESOLVED`.

### 3.2 Verified Payment Missing Invoice (`RULE_VERIFIED_PAYMENT_MISSING_INVOICE`)
* **Action**: Synthesizes an invoice record referencing the payment transaction.
* **Side Effects**: Sets `InvoiceEntity.status` to `PAID`, populates subtotal and total amount from the verified transaction, links billing account, and saves invoice.

### 3.3 Overdue Scheduled Cancellation (`RULE_SCHEDULED_CANCELLATION_OVERDUE`)
* **Action**: Invokes `SubscriptionLifecycleService.processDueScheduledCancellations()`.
* **Side Effects**: Transitions subscription to `CANCELED`, revokes active entitlement projections, clears scheduled cancellation date, and logs lifecycle transition.

### 3.4 Expired Grace Period (`RULE_GRACE_PERIOD_EXPIRED_UNRESOLVED`)
* **Action**: Invokes `SubscriptionLifecycleService.processDueGracePeriodExpirations()`.
* **Side Effects**: Transitions subscription to `EXPIRED`, revokes entitlement projections, logs lifecycle event.

### 3.5 Stuck Renewal Lease Lock (`RULE_RENEWAL_PROCESSING_LEASE_EXPIRED`)
* **Action**: Clears `lockedUntil` / `processingLeaseExpiresAt` and resets status to `SCHEDULED` / `PENDING`.
* **Side Effects**: Allows background renewal scheduler to pick up the renewal occurrence cleanly on the next cycle.

### 3.6 Active Subscription Missing Entitlements (`RULE_ACTIVE_SUBSCRIPTION_MISSING_ENTITLEMENTS`)
* **Action**: Invokes `EntitlementProvisioningService.provisionEntitlements(subscriptionId, plan)`.
* **Side Effects**: Populates all feature entitlements specified by the active plan and evicts any stale Redis cache entries.
