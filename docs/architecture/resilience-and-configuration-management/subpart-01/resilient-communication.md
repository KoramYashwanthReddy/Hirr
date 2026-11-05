# MODULE 06 — RESILIENT INTERNAL HTTP COMMUNICATION

## 1. Resilience Architecture Overview

In distributed architectures, transient network partitions, temporary database lock contention, and downstream service restarts are inevitable. Without robust isolation, a slow or failing downstream dependency can quickly cascade upstream, exhausting thread pools and causing total system outage.

HirrApp establishes a 4-pillar resilience architecture implemented in [`com.hyrrapp.common.communication.resilience`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience):

```mermaid
graph TD
    Caller[Calling Service] --> Ex[ResilientInternalExecutor]
    Ex --> CB[Circuit Breaker: Fast-fail if OPEN]
    CB --> BH[Bulkhead: Bound Concurrent Calls]
    BH --> RP[Retry Policy: Exponential Backoff & Jitter]
    RP --> RC[RestClient: Connection & Read Timeouts]
    RC --> Downstream[Target Microservice]
    CB -.->|On OPEN Failure| FB[Graceful Fallback Supplier]
    BH -.->|On Bulkhead Full| FB
    RP -.->|On Exhaustion| FB
```

---

## 2. Orchestration via `ResilientInternalExecutor`

The [`ResilientInternalExecutor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/ResilientInternalExecutor.java) coordinates the resilience pipeline:

```java
public <T> T execute(String caller, String targetService, HttpMethod method, 
                     boolean hasIdempotencyKey, Supplier<T> action, Supplier<T> fallback) {
    CircuitBreaker cb = circuitBreakerRegistry.getOrCreate(targetService);
    Bulkhead bh = bulkheads.computeIfAbsent(targetService.toLowerCase(), Bulkhead::new);

    Supplier<T> protectedCall = () -> {
        cb.acquirePermission();
        try {
            T result = bh.execute(action);
            cb.onSuccess();
            return result;
        } catch (Throwable t) {
            cb.onFailure(t);
            throw t;
        }
    };

    try {
        return defaultRetryPolicy.executeWithRetry(
            caller, targetService, method, hasIdempotencyKey, protectedCall, metrics);
    } catch (CircuitBreakerOpenException ex) {
        if (fallback != null) {
            log.info("CircuitBreaker OPEN for '{}'. Invoking fallback.", targetService);
            return fallback.get();
        }
        throw ex;
    } catch (BulkheadFullException ex) {
        if (metrics != null) metrics.recordBulkheadRejection(caller, targetService);
        if (fallback != null) {
            log.warn("Bulkhead full for '{}'. Invoking fallback.", targetService);
            return fallback.get();
        }
        throw ex;
    }
}
```

---

## 3. Resilience Component Interactions

| Failure Scenario | Component Handling | Outcome | Metric Recorded |
|---|---|---|---|
| **Downstream unresponsive (TCP Hang)** | `RestClient` Connect/Read Timeout | Request aborted after 3s/5s; reported as timeout failure | `internal.communication.requests` (status=timeout) |
| **Transient 503 / 502 / IOException** | `RetryPolicy` | Retries idempotent calls up to 3 times with exponential backoff & jitter | `internal.communication.retries` |
| **Permanent 400 Bad Request / 404 Not Found** | `RetryPolicy` & `CircuitBreaker` | Immediately returned to caller; **never retried**; ignored by circuit breaker | None (business error) |
| **Repeated 5xx Failures (>= 5 consecutive)** | `CircuitBreaker` | Circuit trips from `CLOSED` to `OPEN`; fast-fails subsequent requests for 10s | `internal.communication.circuit_breaker.tripped` |
| **Traffic Spike on Single Downstream** | `Bulkhead` | Enforces limit of 25 concurrent executions; rejects overflow with `BulkheadFullException` | `internal.communication.bulkhead.rejections` |
| **Circuit Breaker OPEN or Bulkhead Full** | `ResilientInternalExecutor` | Executes pre-registered fallback supplier if provided; otherwise raises exception | `internal.communication.requests` (status=fallback) |

---

## 4. Graceful Degradation & Fallback Design

Fallbacks must maintain data integrity and user experience without returning fabricated or misleading data:
1. **Billing Entitlement Queries**: When `billing-service` is unavailable, `InternalBillingController` fallback permits base tenant operations while logging degraded entitlement mode, preventing customer lockout during billing outages.
2. **Notification Dispatches**: When `notification-service` is temporarily unreachable, notifications are enqueued into the local `outbox_events` table for guaranteed asynchronous replay once downstream recovers.
3. **Recommendation & Search**: Recommendation algorithms fall back to deterministic chronological sorting when the recommendation circuit breaker opens.
