# Module 24 — Retry Policy and Stale Job Recovery Architecture

## 1. Resilience & Reliability Requirements

Distributed schedulers in cloud-native microservices must assume that worker nodes will crash, restart during deployments, or suffer prolonged network partitions. Without robust recovery mechanisms:
1. **Stranded Jobs**: A worker claiming a job and crashing leaves the job in `RUNNING` status indefinitely.
2. **Duplicate Dispatches (Split-Brain)**: A slow worker presumed dead wakes up and attempts to finish a job that has already been recovered and processed by another node.
3. **Thundering Herd**: Immediate, un-jittered retries upon failure overwhelm recovering downstream services.

Module 24 addresses these challenges through **lease expirations, monotonic fencing tokens, and jittered exponential backoff**.

---

## 2. Stale Job Recovery Architecture

```mermaid
sequenceDiagram
    autonumber
    participant NodeA as Worker Node A (Crashed)
    participant DB as PostgreSQL Database
    participant NodeB as Worker Node B (Recovery Sweeper)
    participant Ext as Notification Service

    Note over NodeA,DB: Normal Claim Phase
    NodeA->>DB: UPDATE scheduled_jobs SET status='RUNNING', lease_expires_at=T+30s, fencing_token=1 WHERE id=101
    NodeA->>NodeA: Process begins... (Node A abruptly crashes / OOM)
    
    Note over NodeB,DB: Time passes; lease_expires_at is breached
    NodeB->>DB: SELECT * FROM scheduled_jobs WHERE status='RUNNING' AND lease_expires_at < NOW()
    DB-->>NodeB: Returns Job 101 (Stale, fencing_token=1)
    
    Note over NodeB,DB: Atomic Recovery Claim
    NodeB->>DB: UPDATE scheduled_jobs SET status='RUNNING', fencing_token=2, lease_expires_at=T+30s, worker_id='node-b' WHERE id=101 AND fencing_token=1
    DB-->>NodeB: 1 row updated (Lease acquired)
    
    NodeB->>Ext: Dispatch notification idempotently
    NodeB->>DB: UPDATE scheduled_jobs SET status='COMPLETED' WHERE id=101 AND fencing_token=2
    
    Note over NodeA,DB: Node A recovers from freeze and tries to finalize
    NodeA->>DB: UPDATE scheduled_jobs SET status='COMPLETED' WHERE id=101 AND fencing_token=1
    DB-->>NodeA: 0 rows updated! (Fenced out, zombie prevented)
```

---

## 3. Worker Lease & Fencing Token Specification

### 3.1 Lease Expiration Semantics
When a worker claims an eligible job, it sets a lease expiration window:
$$\text{lease\_expires\_at} = \text{Instant.now()} + \text{leaseDuration} \quad (\text{default: } 30\text{ seconds})$$

Workers executing long-running tasks can refresh their lease periodically via heartbeat. If a worker terminates without releasing its lease, the background sweeper detects jobs where:
```sql
status = 'RUNNING' AND lease_expires_at < :now
```

### 3.2 Monotonic Fencing Token Algorithm
To prevent race conditions where two workers concurrently process the same job:
1. Every job entity maintains a 64-bit integer `fencing_token` initialized to 0.
2. When claiming a stale job, the query enforces:
   ```sql
   UPDATE scheduled_jobs
   SET status = 'RUNNING',
       locked_by_worker_id = :workerId,
       lease_expires_at = :newLeaseExpiresAt,
       fencing_token = fencing_token + 1,
       updated_at = :now
   WHERE id = :id AND fencing_token = :claimedFencingToken
   ```
3. When finalizing the job (`markJobCompleted` or `markJobFailed`), the update is conditioned on the token acquired during the claim:
   ```sql
   UPDATE scheduled_jobs
   SET status = :newStatus,
       completed_at = :now,
       updated_at = :now
   WHERE id = :id AND fencing_token = :claimedFencingToken
   ```
4. If the row count returned is `0`, the worker knows its lease was revoked and recovered by another node. The stale worker halts immediately without corrupting the job state.

---

## 4. Bounded Exponential Backoff with Jitter

When a job experiences a transient failure (e.g. database connection timeout, SMTP 421 rate limit), the scheduler applies a truncated exponential backoff algorithm with full random jitter:

$$T_{\text{backoff}} = \min\left(T_{\text{max}}, T_{\text{base}} \times 2^{\text{attempt}}\right)$$
$$T_{\text{delay}} = \text{random\_between}\left(0.5 \times T_{\text{backoff}}, 1.5 \times T_{\text{backoff}}\right)$$

Where:
- $T_{\text{base}} = 30\text{ seconds}$
- $T_{\text{max}} = 3600\text{ seconds}$ (1 hour)
- $\text{Max Retry Limit} = 5\text{ attempts}$

### Code Implementation
```java
long backoffSeconds = Math.min(3600, (long) (30 * Math.pow(2, Math.max(0, job.getRetryCount()))));
long jitterSeconds = (long) (backoffSeconds * 0.5 + Math.random() * (backoffSeconds * 0.5));
Instant nextRunTime = Instant.now().plusSeconds(jitterSeconds);

jobRepository.markJobForRetryWait(
    job.getId(),
    nextRunTime,
    lastError,
    job.getFencingToken()
);
```

The job transitions to `RETRY_WAIT`. When `Instant.now() >= nextRunTime`, the sweeper transitions it back to `SCHEDULED` for execution.

---

## 5. Failure Classification Matrix

Job failures are classified into two deterministic categories:

| Failure Classification | Transient? | Retryable? | Target Status | Example Cause |
|:---|:---:|:---:|:---|:---|
| `TRANSIENT_NETWORK` | Yes | Yes | `RETRY_WAIT` | Connection reset by peer, TCP socket timeout |
| `DOWNSTREAM_TIMEOUT` | Yes | Yes | `RETRY_WAIT` | 504 Gateway Timeout from email provider |
| `RATE_LIMITED` | Yes | Yes | `RETRY_WAIT` | HTTP 429 Too Many Requests, provider quota delay |
| `PERMANENT_VALIDATION`| No | No | `FAILED` | Invalid email format, missing required payload |
| `POLICY_REJECTED` | No | No | `FAILED` | Tenant blocked, administrative restriction |
| `SUPPRESSED_OR_UNCONSENTED` | No | No | `FAILED` | Recipient email hard bounced or opted out |
| `CANCELLED_BUSINESS_EVENT` | No | No | `CANCELLED` | Interview rescheduled, application withdrawn |

Terminal failures bypass retries, setting `status = FAILED` immediately and recording the root cause in `scheduled_job_executions`.

---

## 6. Execution Audit Trail (`scheduled_job_executions`)

Every attempt—successful, deferred, or failed—is appended to `scheduled_job_executions` with:
- `job_id`: Foreign key reference to the parent job.
- `worker_id`: Unique identifier of the executing instance (`hostname:pid:uuid`).
- `execution_status`: Status of this specific attempt (`SUCCESS`, `FAILURE`, `DEFERRED`, `STALE_RECOVERED`).
- `failure_classification`: Machine-readable classification for error categorization.
- `error_message`: Truncated stack trace or provider error string.
- `execution_duration_ms`: Wall-clock latency for telemetry and APM analysis.
- `fencing_token`: Token value used during the run.

---

## 7. Verification and Test Evidence

In `Module24BackgroundJobSchedulingAndRecoveryTest.java`:
- **Scenario 6 (`testJobRetryWithExponentialBackoff`)**: Proves that transient failures increment `retryCount`, compute exponential backoff, and set state to `RETRY_WAIT`.
- **Scenario 7 (`testStaleJobRecovery`)**: Emulates a worker crash leaving an expired lease, and verifies the recovery sweeper claims the abandoned job and increments `fencingToken`.
- **Scenario 8 (`testFencingTokenProtectsAgainstZombieWorker`)**: Simulates a delayed zombie worker attempting to finalize a recovered job, verifying that the stale update fails (0 rows updated) while the legitimate worker's status remains intact.

