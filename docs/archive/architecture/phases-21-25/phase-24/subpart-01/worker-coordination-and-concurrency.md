# Module 24 — Worker Coordination, Concurrency, and Fencing Tokens

## 1. Concurrency Model & Distributed Claiming

When running multiple instances of `hyrrapp-notification-service` or executing jobs across concurrent thread pools, race conditions must not allow two workers to simultaneously process the same scheduled task.

### 1.1 Atomic Claiming Query
Jobs are claimed atomically at the database level using a conditional `UPDATE`:
```sql
UPDATE scheduled_jobs
SET status = 'RUNNING',
    lease_owner = :workerId,
    lease_expires_at = :leaseExpiresAt,
    fencing_token = fencing_token + 1,
    attempt_count = attempt_count + 1,
    updated_at = :now
WHERE id = :id 
  AND (status IN ('SCHEDULED', 'RETRY_WAIT') OR (status = 'RUNNING' AND lease_expires_at <= :now));
```
- If this query returns `1`, the worker has exclusively acquired the job and the new `fencing_token`.
- If another worker claimed the job concurrently, the query returns `0` and the losing worker immediately skips to the next candidate.

---

## 2. Monotonic Fencing Token Protocol

A classic distributed systems hazard occurs when a worker experiences a long GC pause, network partition, or slow external call:
1. Worker A claims job with `fencing_token = 1` and `lease_expires_at = T1`.
2. Worker A hangs or pauses.
3. Time advances past `T1`. Recovery worker B detects expired lease and claims the job, incrementing `fencing_token = 2`.
4. Worker A unpauses and completes its execution. If Worker A blind-writes its outcome, it would overwrite Worker B's state.

```mermaid
sequenceDiagram
    autonumber
    participant WA as Worker A
    participant DB as Postgres DB (Port 5440)
    participant WB as Recovery Worker B

    WA->>DB: claimJobAtomic(jobId) -> leaseExpiresAt=T1, fencingToken=1
    Note over WA: WA claims successfully, begins execution
    Note over WA: WA pauses (GC / slow downstream timeout)
    Note over DB: Time advances past T1 (lease expires)
    WB->>DB: recoverStaleJobs() detects leaseExpired
    WB->>DB: recoverStaleJobAtomic(jobId) -> status=RETRY_WAIT, fencingToken=2
    Note over DB: Token is now 2
    WA-->>WA: WA unpauses and completes execution
    WA->>DB: finalizeJobAtomic(jobId, claimedFencingToken=1, status=COMPLETED)
    Note over DB: WHERE fencing_token = 1 fails! (Current is 2)
    DB-->>WA: Rows updated = 0
    Note over WA: WA detects 0 rows updated, discards stale finalization!
```

By verifying `WHERE fencing_token = :claimedFencingToken` on finalization, stale workers are safely fenced out from corrupting state.

---

## 3. Short Database Transactions

- The claim query executes in a dedicated short transaction and commits immediately.
- External side-effects (e.g. suppression verification, consent checks, email generation) execute **outside** any database lock.
- Finalization executes in a subsequent short transaction.
- Database connections are never held open during slow external provider or network interactions.

