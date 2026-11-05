# SERVICE TIMEOUT BUDGETS & DEADLINE GOVERNANCE
## Hierarchical Distributed Timeout Budgets Across HirrApp Communication Boundaries

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 25 of 50  
**Status:** PASS  

---

## 1. Timeout Budget Principles

In a distributed microservice topology, timeout misconfiguration is a primary source of cascading failures and retry amplification. HirrApp enforces hierarchical timeout budgets:
1. **Outer Deadline Bounds Inner Deadlines:** Gateway timeout > Calling service budget > Downstream service timeout.
2. **Total Retry Budget <= Operation Deadline:** All retry attempts and exponential backoff sleeps must complete within the allocated deadline.
3. **No Unbounded Operations:** Every network socket and database query has explicit, verified timeout limits.

```
+-----------------------------------------------------------------------------------+
| Gateway Timeout Budget: 5,000 ms                                                  |
+-----------------------------------------------------------------------------------+
       |
       v
+-----------------------------------------------------------------------------+
| Calling Service Operation Budget: 3,000 ms                                  |
| (Initial Call: ~500ms) + (Backoff 1: 100ms) + (Attempt 2: ~500ms) <= 3000ms |
+-----------------------------------------------------------------------------+
       |
       v
+-------------------------------------------------------+
| Downstream Socket Connect: 1,000 ms                   |
| Downstream Socket Read: 2,000 ms                      |
+-------------------------------------------------------+
```

---

## 2. Per-Service Timeout Budget Inventory

| Service Boundary | Connect Timeout | Read Timeout | Max Operation Deadline | Caller Budget | Retry Delay (Initial / Max) | Max Attempts |
|---|---|---|---|---|---|---|
| **Gateway -> Job Service** | 1,000 ms | 3,000 ms | 4,000 ms | 5,000 ms | 100 ms / 1,000 ms | 2 |
| **Gateway -> Company Service** | 1,000 ms | 2,000 ms | 3,000 ms | 5,000 ms | 100 ms / 500 ms | 3 |
| **Gateway -> Auth Service** | 1,000 ms | 2,000 ms | 2,500 ms | 5,000 ms | Non-retryable (except GET) | 1 |
| **Gateway -> Application Service** | 1,000 ms | 3,000 ms | 4,000 ms | 5,000 ms | 100 ms / 1,000 ms (Idempotent only) | 2 |
| **Gateway -> Interview Service** | 1,000 ms | 3,000 ms | 4,000 ms | 5,000 ms | 100 ms / 1,000 ms (Idempotent only) | 2 |
| **Job Service -> Form Engine** | 500 ms | 1,500 ms | 2,000 ms | 3,000 ms | 50 ms / 200 ms | 2 |
| **Any Service -> Redis Cache** | 200 ms | 500 ms | 800 ms | 2,000 ms | Non-retryable (Fail-open to cache miss) | 1 |
| **Any Service -> Redis Rate Limiter** | 100 ms | 250 ms | 400 ms | 1,000 ms | Non-retryable (Fail-closed or local fallback) | 1 |
| **Outbox Relay -> Kafka Broker** | 2,000 ms | 5,000 ms | 15,000 ms | Background Job | 500 ms / 5,000 ms | 5 |

---

## 3. Deadline Enforcement in Code

In `RetryPolicy.java`:
```java
// Check remaining deadline budget before sleeping and retrying
Duration elapsed = Duration.between(startTime, Instant.now());
Duration remaining = maxOperationDuration.minus(elapsed);
if (remaining.toMillis() <= backoff.toMillis()) {
    log.warn("Operation deadline exceeded for call to '{}' (remaining={}ms, backoff={}ms). Halting retries.",
            targetService, remaining.toMillis(), backoff.toMillis());
    break;
}
```

This prevents the caller from wasting thread time retrying an operation that will be rejected by the upstream gateway or user client anyway.
