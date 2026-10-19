# HirrApp Module 37: Stale Operation Recovery & Reconciliation Engine

---

## 1. Background Recovery Engine

The `DistributedOperationRecoveryScheduler` operates on a configurable interval (default: 60 seconds) to identify operations abandoned due to crashed application nodes, pod evictions, or thread starvation.

### Stale Lease Detection Query
```sql
SELECT e FROM BillingIdempotencyEntity e 
WHERE e.status IN ('PENDING', 'RECEIVED', 'IN_PROGRESS', 'WAITING_FOR_EXTERNAL_RESULT') 
  AND e.expiresAt < :cutoff
```

### Recovery Decision Matrix

```mermaid
flowchart TD
    Start[Expired Lease Detected] --> CheckStatus{Status == WAITING_FOR_EXTERNAL_RESULT?}
    CheckStatus -- Yes --> ReconcileRequired[Set Status = RECONCILIATION_REQUIRED<br/>Category = EXTERNAL_TIMEOUT_RECONCILIATION]
    CheckStatus -- No --> CheckAttempts{attemptCount >= 3?}
    CheckAttempts -- Yes --> MaxAttempts[Set Status = RECONCILIATION_REQUIRED<br/>Category = MAX_ATTEMPTS_EXCEEDED]
    CheckAttempts -- No --> Reschedule[Set Status = RETRY_SCHEDULED<br/>ownerWorkerId = null<br/>Allow safe background retry]
```

---

## 2. External Provider Timeout Handling

When invoking payment gateways (such as Razorpay or Stripe):
1. A network timeout or HTTP 5xx does not prove that the payment failed; it may have succeeded on the gateway.
2. The engine catches network timeouts and transitions the operation to `OUTCOME_UNKNOWN`.
3. Subsequent retry attempts with the same idempotency key are rejected with `IdempotencyReconciliationRequiredException`.
4. The system awaits authoritative resolution via:
   - Webhook callback consumption.
   - Gateway status query / polling.
   - Super Admin manual reconciliation.

---

## 3. Administrative Reconciliation Actions

Super Administrators can execute safe reconciliation actions via:
`POST /api/v1/admin/operation-coordination/{id}/reconcile?resolution=<ACTION>`

| Resolution Action | Preconditions | Target Status | Description |
| :--- | :--- | :--- | :--- |
| `RESOLVE_SUCCESS` | Authoritative settlement verified on provider gateway | `SUCCEEDED` | Records successful completion and enables result replay. |
| `ALLOW_RETRY` | Confirmed no side-effect occurred at provider | `FAILED_RETRYABLE` | Permits safe re-execution under the same idempotency key. |
| `TERMINATE_FAILURE` | Operation permanently rejected / declined | `FAILED_FINAL` | Marks permanent failure and rejects future attempts. |
| `CANCEL` | Request explicitly superseded or invalidated | `CANCELLED` | Voids operation and prevents further processing. |
