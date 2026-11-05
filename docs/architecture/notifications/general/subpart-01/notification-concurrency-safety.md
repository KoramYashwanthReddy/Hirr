# Notification Concurrency Safety Architecture

## 1. Concurrency Threats & Race Condition Analysis

In a high-throughput, multi-instance microservices environment, concurrent operations expose three critical race conditions if not governed by atomic mechanisms:

1. **Check-Then-Act Over-Allocation Race:**
   - *Threat:* Two requests arrive simultaneously for a tenant with remaining quota = 1. Both threads read `consumed < quota` and proceed to execute, resulting in `consumed = 2` (exceeding the hard limit).
   - *Mitigation:* Eliminated via PostgreSQL atomic conditional updates:
     ```sql
     UPDATE notification_usage_records
     SET reserved_count = reserved_count + :units, updated_at = :now
     WHERE tenant_id = :tenantId AND feature_key = :featureKey AND period_key = :periodKey
       AND (consumed_count + reserved_count + :units) <= quota_limit;
     ```
     If another thread claims the remaining unit first, the second thread's query updates 0 rows and is immediately denied with `USAGE_LIMIT_REACHED`.

2. **Duplicate Ingestion & Retry Race:**
   - *Threat:* Network timeouts cause a client or message broker to retry a request while the original request is still in-flight.
   - *Mitigation:* Guaranteed by database unique constraints:
     `uk_notif_usage_res_tenant_idemp UNIQUE (tenant_id, feature_key, idempotency_key)`
     A retry with an identical `idempotencyKey` queries the existing reservation and returns `idempotentReplay = true` without decrementing quota a second time.

3. **Multi-Instance Distributed Rate Limiting Race:**
   - *Threat:* Application instances evaluating rate limits independently using process-local memory allow traffic spikes of $N \times \text{limit}$.
   - *Mitigation:* Distributed rate limiting via Redis Lua script executing atomic `INCRBY` and `EXPIRE` over a shared cluster key `ratelimit:tenant:{tenantId}:{featureKey}`.

---

## 2. Multi-Instance Concurrency Test Evidence

In `Module28NotificationEntitlementAndUsageControlTest.shouldPreventCheckThenActRaceConditionConcurrently`:
- **Scenario:** 20 concurrent threads simultaneously attempt quota reservations against a tenant with exactly 8 remaining units.
- **Execution:** Coordinated via `CountDownLatch` across an `ExecutorService`.
- **Result:**
  - Exactly **8** threads succeeded in reserving units.
  - Exactly **12** threads were denied with `USAGE_LIMIT_REACHED`.
  - Zero over-allocation occurred ($0 \le \text{consumed} \le 8$).

---

## 3. Database Constraints & Versioning

- **Optimistic Locking:** `NotificationUsageRecord` incorporates `@Version Long version` to detect and prevent dirty read anomalies during administrative adjustments or manual reconciliations.
- **Unique Indexes:**
  - `uk_notif_usage_tenant_feature_period`: Guarantees one usage record per tenant per feature per period.
  - `uk_notif_usage_res_id`: Ensures reservation UUID uniqueness across all instances.
  - `uk_notif_usage_res_tenant_idemp`: Enforces tenant-scoped idempotency.

