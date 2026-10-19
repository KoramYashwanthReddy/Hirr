# Module 36: Concurrency Control & Locking Strategy

## 1. Concurrency Strategy Matrix

| Domain Operation | Entity Locked | Lock Mode | Invariants Enforced | Concurrency Failure Mode |
|---|---|---|---|---|
| **Subscription Renewal** | `SubscriptionEntity` | `PESSIMISTIC_WRITE` | `currentPeriodEnd <= expectedPeriodEnd` | Duplicate renewal suppressed; no duplicate invoice/charge. |
| **Refund Processing** | `PaymentTransactionEntity` | `PESSIMISTIC_WRITE` | `sum(refunds) + proposed <= tx.amount` | Rejection with `PAYMENT_FAILED` on excess; Idempotency replay returned safely. |
| **Seat Allocation** | `CompanySeatPolicyEntity` | `PESSIMISTIC_WRITE` | `activeSeats < customSeatLimit` | Rejection with `SUBSCRIPTION_LIMIT_EXCEEDED` when full. |
| **Collaborative Updates** | `SubscriptionEntity`, `EnterpriseContractEntity`, `SubscriptionExceptionEntity` | Optimistic `@Version` | Row version equality | Bounded retries (3 attempts) with exponential backoff, then `HTTP 409 Conflict`. |

---

## 2. Pessimistic Write Locking (`FOR UPDATE`)

### When Used:
1. **Financial Boundary Gates**: Where two concurrent transactions reading the same row could both proceed and cause irreversible monetary loss (e.g., cumulative refund exceeding original charge).
2. **Renewal Period Advancement**: Where scheduled workers might race to claim the same expiring subscription.
3. **Seat Capacity Enforcement**: Where two company admins might simultaneously assign the 10th seat of a 10-seat plan.

### Rules & Best Practices:
- **Lock Ordering**: Locks are acquired on parent aggregates first (`PaymentTransactionEntity` before `RefundEntity`; `CompanySeatPolicyEntity` before `CompanySeatAllocationEntity`).
- **Short Critical Sections**: No network I/O, webhook calls, payment provider SDK invocations, or emails are dispatched while holding a database lock.
- **Transaction Propagation**: Executed under `Isolation.READ_COMMITTED` with `Propagation.REQUIRED` (or `REQUIRES_NEW` where sub-transactions are necessary).

---

## 3. Optimistic Locking (`@Version`)

### When Used:
1. Lifecycle status changes (Active -> Paused -> Cancelled).
2. Contract term drafts and approvals.
3. Subscription exception adjustments.

### Bounded Retry Mechanism:
```java
int attempt = 0;
while (true) {
    attempt++;
    try {
        return applyUpdateInTransaction(subscriptionId, updateAction);
    } catch (ObjectOptimisticLockingFailureException | OptimisticLockException ex) {
        conflictRegistry.recordOptimisticConflict("SUBSCRIPTION", String.valueOf(subscriptionId), ...);
        if (attempt >= retries) throw ex;
        Thread.sleep(Math.min(50L * (1L << (attempt - 1)), 400L));
    }
}
```
Stale edits that fail all retry attempts are translated to standard HTTP `409 Conflict` with a user-friendly instruction to refresh authoritative data.
