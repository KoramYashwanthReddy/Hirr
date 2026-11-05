# Module 37 — Cache Reconciliation and Recovery

## 1. Overview

During network blips or Redis restarts, cache invalidation commands sent via transactional `afterCommit` hooks may fail to reach Redis. If left unmonitored, the cache entry remains permanently out of sync with PostgreSQL until natural TTL expiration.

This document describes the automated reconciliation, failure tracking, and recovery procedures implemented in Module 37.

---

## 2. Invalidation Failure Tracking

Cache invalidation failures are recorded in two complementary layers:

```mermaid
flowchart TD
    InvalReq[Cache Invalidation Attempt] --> ExecuteRedis[Execute Redis Deletion]
    ExecuteRedis -- Failure --> RecordDB[Write to PostgreSQL distributed_cache_invalidation_events (status=FAILED)]
    ExecuteRedis -- Failure --> RecordRing[Record in InvalidationFailureTracker (Bounded Ring 200)]
    RecordDB --> OperatorUI[Super Admin Cache Dashboard]
    RecordRing --> Micrometer[Metrics & SRE Alerting]
```

1. **Persistent Audit Table (`distributed_cache_invalidation_events`)**:
   - Persists all failed events across restarts.
   - Stores `namespace`, `cache_key_pattern`, `tenant_id`, `reason`, `retry_count`, and `error_message`.
2. **In-Memory Ring Buffer (`InvalidationFailureTracker`)**:
   - Bounded thread-safe queue (`ConcurrentLinkedDeque<FailureRecord>`) holding the last 200 failures.
   - Provides instant diagnostics without requiring database queries.

---

## 3. Reconciliation and Retry Operations

Super Administrators and background recovery jobs can reconcile and heal divergent caches via REST endpoints:

### 3.1 Single Event Retry
- **Endpoint**: `POST /api/v1/admin/cache/distributed/invalidations/{id}/retry`
- **Behavior**:
  - Re-attempts Redis pattern deletion.
  - If successful, transitions event status to `COMPLETED` and sets `completed_at = now()`.
  - If Redis fails again, increments `retry_count` and updates `error_message`.

### 3.2 Bulk Failed Invalidation Retry
- **Endpoint**: `POST /api/v1/admin/cache/distributed/invalidations/retry-all?maxRetries=5`
- **Behavior**:
  - Queries all events in status `FAILED` where `retry_count < maxRetries`.
  - Iterates through events and re-executes evictions.
  - Returns total successfully retried count.

---

## 4. Disaster Recovery Procedure (Redis Restart)

When Redis is restarted or replaced with a new instance:
1. **Zero Database Corruption**: Because PostgreSQL is the authoritative canonical store, all cache state in Redis can safely vanish without data loss.
2. **Cold Start Warmup**:
   - Application instances start serving reads with graceful cache-aside misses.
   - Request coalescing prevents thundering herds against PostgreSQL.
   - Popular catalog entities (subscription tiers, published jobs) are smoothly repopulated.

