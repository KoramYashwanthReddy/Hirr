# Module 37 — Redis Outage and Fallback Policies

## 1. Overview

Distributed caches are network dependencies subject to network partitions, cluster failovers, and transient outages. An enterprise application must define clear, non-AI deterministic degradation policies per workload type rather than crashing or hanging when Redis becomes unreachable.

This document details the operational behavior enforced by `RedisOutagePolicyCoordinator`.

---

## 2. Workload-Specific Outage Strategy Matrix

| Cache Workload Type | Architectural Role | Outage Degradation Policy | Security / Consistency Guarantee |
|:---|:---|:---|:---|
| `PERFORMANCE_CACHE` | Read acceleration (e.g. jobs, recommendations, company profiles) | **GRACEFUL FALLBACK**: Query PostgreSQL directly. Increment fallback metric. Activate 10s circuit breaker. | **Zero Downtime**: Users experience normal application functionality with slightly higher query latency. |
| `RATE_LIMITER` | Abuse & DDoS prevention | **BOUNDED LOCAL FALLBACK**: Transition to bounded in-memory sliding window buckets (`ConcurrentHashMap` capped at 20,000 buckets). | **Zero Fail-Open**: Rate limits continue to be enforced per instance. |
| `DISTRIBUTED_LOCK` | Coordination across instances | **CANONICAL DB ANCHOR**: Fall back to PostgreSQL pessimistic row locks (`SELECT ... FOR UPDATE`) or abort critical section. | **Zero Data Corruption**: Never permit concurrent execution without an authoritative lock anchor. |
| `IDEMPOTENCY_COORDINATION` | Payment & webhook deduplication | **CANONICAL DB ANCHOR**: Rely on PostgreSQL unique constraints (`ON CONFLICT DO NOTHING`) on the transaction table. | **Financial Correctness**: Guarantees no double-charge or duplicate event execution. |
| `SESSION_AUTH` | JWT revocation and blacklist check | **FAIL CLOSED**: Reject access (`SecurityException`) if revocation status cannot be definitively validated. | **High Security**: Prevents compromised or logged-out tokens from bypassing authentication during Redis outages. |

---

## 3. Circuit Breaker and Log Throttling

When Redis becomes unreachable, naive retry loops flood logs with thousands of stack traces per second, exhausting disk space.

`RedisCacheService` implements:
1. **Circuit Breaker Cooldown (10 seconds)**:
   - When a connection failure occurs, `circuitOpen = true` and `circuitOpenUntilEpochMs = now + 10_000`.
   - Subsequent cache operations during the cooldown period immediately take the graceful fallback path without attempting network I/O.
2. **Log Throttling (30 seconds)**:
   - Warning messages are throttled to a maximum of once per 30 seconds:
     ```java
     if (now - lastLog >= LOG_THROTTLE_MS) {
         log.warn("Redis is degraded or unreachable. Suppressing repeated connection warnings...");
     }
     ```

