# Module 28 — Redis Cache and Invalidation Strategy

## 1. Overview

While PostgreSQL remains the authoritative, durable source of truth for quotas, high-throughput recruitment operations require low latency. Module 28 incorporates Redis as a fast-path read cache and live counter synchronizer, paired with resilient fail-soft fallbacks to ensure uninterrupted operation during cache unavailability.

---

## 2. Redis Key Topology

| Key Pattern | Data Structure | TTL | Purpose |
| :--- | :--- | :--- | :--- |
| `recruitment:entitlements:tenant:{companyId}` | String (JSON) | 5 minutes | Cached evaluation contract from Module 27 (`RecruitmentEntitlementEvaluationContractDto`). |
| `recruitment:quota:counter:{companyId}:{featureKey}` | Hash | 15 minutes | Real-time usage counters: `quotaLimit`, `committedUsage`, `activeReservedUsage`, `effectiveUsage`, `remainingUnits`. |

---

## 3. Cache Synchronization Flow

```mermaid
sequenceDiagram
    participant App as Recruitment Enforcement Service
    participant PG as PostgreSQL (Authoritative)
    participant Redis as Redis Cache

    Note over App, Redis: 1. Reservation Event
    App->>PG: BEGIN Transaction
    App->>PG: SELECT ... FOR UPDATE (Lock Period)
    App->>PG: Increment active_reserved_usage
    App->>PG: INSERT Reservation (Status: RESERVED)
    App->>PG: COMMIT Transaction
    
    App->>Redis: HSET recruitment:quota:counter:{tenant}:{feat}
    App->>Redis: EXPIRE 900s
    
    Note over App, Redis: 2. Commit Event
    App->>PG: BEGIN Transaction
    App->>PG: active_reserved_usage -= Q, committed_usage += Q
    App->>PG: UPDATE Reservation (Status: COMMITTED)
    App->>PG: INSERT Ledger Entry
    App->>PG: COMMIT Transaction
    
    App->>Redis: HSET updated counters
```

---

## 4. Cache Invalidation Triggers

The cache is actively invalidated under the following events:
1. **Subscription Plan Upgrade / Downgrade:** When Module 26 changes subscription status or Module 27 publishes new plan versions, `invalidateUsageCache(companyId)` flushes all `recruitment:quota:counter:{companyId}:*` and `recruitment:entitlements:tenant:{companyId}` keys.
2. **Quota Reconciliation:** When background reconciliation expires stale reservations, cache entries for affected companies are immediately resynchronized.
3. **Manual Administrative Invalidation:** Super admins can flush caches on demand via management endpoints.

---

## 5. Fail-Soft Redis Resilience

Redis is treated as an ephemeral optimization layer. If Redis encounters timeouts, connection refusals, or crashes:
- The service catches Redis exceptions and logs warning telemetry (`Redis quota counter sync warning: ...`).
- Execution falls through gracefully to PostgreSQL.
- Quota reservations, commits, and releases continue to function normally with zero data loss or downtime.
- Verified in automated test case: `case19_redisOutageFallback_persistsAuthoritativeStateInDatabase`.

