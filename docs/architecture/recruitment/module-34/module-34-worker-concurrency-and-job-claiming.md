# Module 34 — Worker Concurrency & Job Claiming

## 1. Multi-Instance Concurrency Safety
When HirrApp runs across multiple horizontal container instances, background jobs must never be processed concurrently by multiple workers. This is enforced via row-level database leases and monotonically increasing fencing tokens:

### 2. Atomic Claim Query
```sql
SELECT j FROM BackgroundJobEntity j 
WHERE j.status IN :statuses 
  AND j.nextAttemptAt <= :now 
  AND j.paused = false 
  AND (j.claimUntil IS NULL OR j.claimUntil < :now) 
ORDER BY j.priority ASC, j.nextAttemptAt ASC
```
Each candidate row is locked and claimed inside a `REQUIRES_NEW` transaction:
- `ownerWorkerId`: Unique ID identifying the executing container instance (e.g., `worker-a1b2c3d4`).
- `claimToken`: Random UUID assigned to the claim.
- `claimUntil`: Expiration timestamp (default 60 seconds from claim time).
- `executionVersion`: Fencing token incremented on each claim attempt.

### 3. Fencing Token Verification
Before recording job completion or scheduling retry, the orchestration engine verifies:
```java
if (!Objects.equals(job.getExecutionVersion(), claimed.fencingToken()) ||
    !Objects.equals(job.getClaimToken(), claimed.claimToken())) {
    log.error("Stale worker attempt detected for jobId={}: token mismatch", jobId);
    return; // Reject stale write
}
```
If a worker was stalled by JVM garbage collection and its lease expired, any delayed write it attempts will fail fencing verification, preventing split-brain state updates.

