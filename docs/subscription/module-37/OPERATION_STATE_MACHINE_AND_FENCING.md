# HirrApp Module 37: Operation State Machine & Fencing Token Protocol

---

## 1. Operation Lifecycle State Machine

The coordination engine governs operations across an explicit 8-state model:

```mermaid
stateDiagram-v2
    [*] --> RECEIVED: Durable Request Registration
    RECEIVED --> IN_PROGRESS: Worker Claim (Fencing Token = 1)
    IN_PROGRESS --> WAITING_FOR_EXTERNAL_RESULT: External Provider Call Dispatched
    WAITING_FOR_EXTERNAL_RESULT --> SUCCEEDED: Authoritative Settlement Confirmed
    IN_PROGRESS --> SUCCEEDED: Local Transaction Committed
    IN_PROGRESS --> FAILED_RETRYABLE: Transient Exception
    IN_PROGRESS --> FAILED_FINAL: Validation / Non-Retryable Error
    WAITING_FOR_EXTERNAL_RESULT --> OUTCOME_UNKNOWN: Gateway Timeout / Network Disruption
    OUTCOME_UNKNOWN --> RECONCILIATION_REQUIRED: Lease Lapsed / Manual Review Needed
    FAILED_RETRYABLE --> RETRY_SCHEDULED: Exponential Backoff Configured
    RETRY_SCHEDULED --> IN_PROGRESS: Worker Reclaim (Fencing Token Incremented)
    RECONCILIATION_REQUIRED --> SUCCEEDED: Admin Resolved as Success
    RECONCILIATION_REQUIRED --> FAILED_RETRYABLE: Admin Authorized Safe Retry
    RECONCILIATION_REQUIRED --> FAILED_FINAL: Admin Terminated as Failure
    RECONCILIATION_REQUIRED --> CANCELLED: Admin Cancelled
    SUCCEEDED --> [*]: 24-Hour Retention / Safe Replay
    FAILED_FINAL --> [*]: Permanent Terminal State
    CANCELLED --> [*]: Voided State
```

---

## 2. State Invariants & Behavioral Rules

| State | Mutability | Replay Behavior | Concurrent Request Policy |
| :--- | :--- | :--- | :--- |
| `RECEIVED` | Transient | Wait / In-Progress | Blocks new registration; same worker executes. |
| `IN_PROGRESS` | Active Lease | Throws `IdempotencyInProgressException` | Blocks concurrent workers while lease is active. |
| `WAITING_FOR_EXTERNAL_RESULT` | Active Lease | Throws `IdempotencyInProgressException` | Blocks execution; awaiting webhook or settlement inquiry. |
| `RETRY_SCHEDULED` | Idle | Re-claims lease | New worker reclaims lease and increments fencing token. |
| `SUCCEEDED` | Immutable | Returns Cached Result | No side-effects re-executed. |
| `FAILED_RETRYABLE` | Transient | Eligible for Retry | Increment attempt count and resume. |
| `FAILED_FINAL` | Immutable | Replays Terminal Error | Rejects all retries with same key. |
| `OUTCOME_UNKNOWN` | Ambiguous | Throws `IdempotencyReconciliationRequiredException` | Blind retry prohibited. |
| `RECONCILIATION_REQUIRED` | Ambiguous | Throws `IdempotencyReconciliationRequiredException` | Awaits administrative or scheduled reconciliation. |
| `CANCELLED` | Terminal | Replays Cancelled Status | Prohibits further execution. |

---

## 3. Fencing Token Concurrency Safeguard

In distributed systems, a process may experience an unexpected stop-the-world garbage collection pause, network partition, or slow external I/O that causes its lease to expire. While this worker is suspended, a recovery daemon reassigns the lease to a new worker.

Without a fencing token, when the suspended worker resumes, it would attempt to commit its stale result to the database, overwriting the new worker's work.

### Protocol Specification

1. When an operation is first claimed, `fencing_token` is initialized to `1L`.
2. Whenever a lease expires and is reclaimed by another worker, `fencing_token` is incremented monotonically:
   $$\text{fencing\_token}_{\text{new}} = \text{fencing\_token}_{\text{old}} + 1$$
3. Every operation completion or heartbeat update asserts fencing token alignment:
   ```sql
   UPDATE billing_idempotency_records
   SET status = 'SUCCEEDED',
       response_payload = :payload,
       completed_at = :now
   WHERE id = :id
     AND owner_worker_id = :workerId
     AND fencing_token = :fencingToken;
   ```
4. If zero rows are updated, the engine detects that the worker has been superseded and throws `StaleWorkerFencingException`.
