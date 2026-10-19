# CONCURRENCY, LEASE MANAGEMENT & DISASTER RECOVERY

---

## 1. Concurrency Handling & PostgreSQL Constraints

In distributed multi-instance deployments, simultaneous identical requests may arrive within microseconds of each other (e.g. rapid double-clicking on checkout buttons or duplicate webhook deliveries from cloud gateways).

### Concurrency Flow

1. Worker A and Worker B simultaneously attempt to register key `PAY-REQ-001` under `ACCOUNT:101`.
2. Both query `findByScopeAndIdempotencyKey`. Both observe `Optional.empty()` due to read isolation.
3. Both attempt `billingIdempotencyRepository.saveAndFlush(newRecord)`.
4. PostgreSQL's unique constraint `uq_billing_idempotency_scope_key` enforces that only **Worker A** succeeds.
5. **Worker B** intercepts `DataIntegrityViolationException` / constraint violation.
6. Worker B catches this exception, reloads the record persisted by Worker A, and either:
   - Throws `IdempotencyInProgressException` (HTTP 409) if Worker A is actively running.
   - Waits and returns Worker A's cached result if completed.

---

## 2. Worker Leases & Crash Recovery

When a worker starts processing, it acquires an execution lease (default: **15 minutes**):
$$\text{leaseExpiresAt} = \text{now}() + 15\text{ minutes}$$

### Crash Recovery Scenario
- If Worker A crashes (OOM, container restart, network partition) while `status = IN_PROGRESS`, the record remains in PostgreSQL.
- When the client retries after the lease expiration time ($t > \text{leaseExpiresAt}$):
  1. The system checks `isLeaseExpired()`.
  2. Because the previous lease expired without completion, the new worker **reclaims the lease**:
     - Status is kept/reset to `IN_PROGRESS`.
     - `leaseExpiresAt` is extended by an additional 15 minutes.
     - `retryCount` is incremented.
  3. Execution proceeds safely rather than being permanently deadlocked.

---

## 3. Ambiguous Outcomes & Fail-Closed Protection

If an outbound call to a payment gateway experiences a socket timeout or gateway connection drop after submitting the charge, the system cannot know whether the gateway successfully charged the card or aborted.

### Guard Strategy:
1. `IdempotencyServiceImpl` marks the record as `OUTCOME_UNKNOWN` or `RECONCILIATION_REQUIRED`.
2. Subsequent client retries are blocked with `IdempotencyReconciliationRequiredException` (HTTP 409).
3. The record is flagged for automated status lookup or Super Admin manual reconciliation (`ALLOW_RETRY`, `RESOLVE_SUCCESS`, `TERMINATE_FAILURE`).
4. Blind retries that could charge the customer a second time are strictly prohibited.
