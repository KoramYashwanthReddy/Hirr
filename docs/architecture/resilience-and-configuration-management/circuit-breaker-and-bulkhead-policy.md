# MODULE 06 — CIRCUIT BREAKER & BULKHEAD ISOLATION POLICY

## 1. Circuit Breaker Architecture & State Machine

The Circuit Breaker pattern prevents client applications from endlessly repeating calls against an already failing downstream dependency.

### 1.1. State Machine Transitions
Implemented in [`CircuitBreaker.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/CircuitBreaker.java):

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN : consecutiveFailures >= failureThreshold (5)
    OPEN --> HALF_OPEN : elapsedTime >= openDuration (10s)
    HALF_OPEN --> CLOSED : trialCalls succeed (>= 3 consecutive)
    HALF_OPEN --> OPEN : any trialCall fails
```

1. **CLOSED State (Normal Operation)**:
   * Requests execute normally against downstream service.
   * Successful calls reset `consecutiveFailures` counter to 0.
   * Transient network errors and 5xx responses increment `consecutiveFailures`.
   * **4xx client errors are ignored** (they do not count toward circuit tripping).
2. **OPEN State (Fast-Fail Mode)**:
   * Reached when `consecutiveFailures >= failureThreshold` (default: 5).
   * Tripping records metric: `internal.communication.circuit_breaker.tripped`.
   * All incoming requests immediately throw [`CircuitBreakerOpenException`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/CircuitBreakerOpenException.java) without executing the network call.
   * If a fallback supplier is provided, it is invoked immediately with zero network delay.
3. **HALF_OPEN State (Probe / Recovery Mode)**:
   * Automatically entered when `openDuration` (default: 10 seconds) expires.
   * Allows a bounded number of trial requests (`halfOpenPermits`, default: 3).
   * If all trial requests succeed, the circuit resets to `CLOSED`.
   * If any trial request fails, the circuit immediately returns to `OPEN` for another full duration.

---

## 2. Bulkhead Concurrency Limiter & Resource Isolation

The Bulkhead pattern isolates individual downstream dependencies, preventing a slowdown in one service from saturating all worker threads of the caller.

### 2.1. Semaphore Isolation Mechanics
Implemented in [`Bulkhead.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/Bulkhead.java):

```java
public <T> T execute(Supplier<T> action) {
    boolean acquired = false;
    try {
        acquired = semaphore.tryAcquire(maxWaitDuration.toMillis(), TimeUnit.MILLISECONDS);
        if (!acquired) {
            log.warn("Bulkhead permit acquisition timed out after {}ms for service '{}' (active={}/{})",
                    maxWaitDuration.toMillis(), serviceName, maxConcurrent - semaphore.availablePermits(), maxConcurrent);
            throw new BulkheadFullException(serviceName, maxConcurrent);
        }
        return action.get();
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new RuntimeException("Bulkhead execution interrupted for: " + serviceName, e);
    } finally {
        if (acquired) {
            semaphore.release();
        }
    }
}
```

### 2.2. Configuration Parameters:
* **`bulkheadMaxConcurrentCalls`**: 25 concurrent calls per service.
* **`bulkheadMaxWaitDurationMs`**: 250 milliseconds maximum wait before throwing `BulkheadFullException`.
* **Rejection Metric**: `internal.communication.bulkhead.rejections` tagged with `caller` and `target_service`.

---

## 3. Database Connection Pool Isolation (HikariCP)

In addition to HTTP bulkheads, database connection pools are isolated per service:
* **Monolith Pool (`HikariPool-1`)**: Max 20 connections, 30s max lifetime, 250ms leak detection threshold.
* **Notification Service Pool**: Max 10 connections, isolated schema.
* **Billing Service Pool**: Max 10 connections, isolated schema.

Because the microservices maintain dedicated connection pools, a spike in billing checkout traffic can never starve background notification deliveries or user authentication threads in the monolith.
