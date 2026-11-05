# Module 10 — Timeout, Retry & Circuit Breaker Policy Specification

## 1. Scope & Purpose

This document details the exact configuration, runtime policies, error classifications, state transition models, and operational SLAs governing network interaction in HirrApp's distributed communication architecture.

---

## 2. Timeout Policy Specification

### 2.1 Timeout Tier Hierarchy

| Layer | Type | Default Value | Maximum Bound | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **Edge Gateway Ingress** | Downstream Gateway Request Timeout | 5,000 ms | 10,000 ms | Total budget allowed for gateway to return a response to client browser/client app. |
| **Internal HTTP Client** | TCP Connect Timeout | 1,500 ms | 3,000 ms | Maximum time allowed to establish TCP + TLS connection to internal dependency. |
| **Internal HTTP Client** | Socket Read Timeout | 3,500 ms | 5,000 ms | Maximum elapsed time between data packets during HTTP response body transfer. |
| **Bulkhead Wait** | Semaphore Wait Timeout | 250 ms | 500 ms | Maximum duration a thread may block waiting for an available concurrency permit. |
| **Operation Deadline Budget** | End-to-End Method Budget | 5,000 ms | 10,000 ms | Total elapsed wall-clock budget spanning initial attempt, network delays, and retry backoffs. |

### 2.2 Deadline Budget Execution Algorithm

```
function executeWithDeadline(targetService, httpMethod, action, deadlineMs):
    startTime = currentTimeMillis()
    attempt = 0

    while true:
        elapsed = currentTimeMillis() - startTime
        remainingBudget = deadlineMs - elapsed
        
        if remainingBudget <= 0:
            throw TimeoutException("Operation deadline exceeded for call to " + targetService)
            
        try:
            return executeWithBulkheadAndCircuitBreaker(targetService, action)
        catch Exception ex:
            attempt++
            if not isRetryEligible(httpMethod, ex, attempt):
                throw ex
                
            backoffDelay = calculateBackoff(attempt)
            remainingBudgetAfterDelay = deadlineMs - (currentTimeMillis() - startTime)
            
            // Abort retry if backoff delay exceeds remaining total deadline budget
            if backoffDelay >= remainingBudgetAfterDelay:
                log.warn("Operation deadline exceeded for call to '{}' (remaining={}ms, backoff={}ms). Halting retries.",
                         targetService, remainingBudgetAfterDelay, backoffDelay)
                throw ex
                
            sleep(backoffDelay)
```

---

## 3. Retry Policy & Idempotency Governance

### 3.1 Eligibility Decision Matrix

| HTTP Status / Exception Condition | Safe Idempotent (GET, HEAD, OPTIONS) | Idempotent Mutation (PUT, DELETE) | Non-Idempotent (POST) with Idempotency Key | Non-Idempotent (POST) without Key | Action Taken |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **400 Bad Request** | No | No | No | No | Fail-fast immediately. Return 400 RFC 7807 problem details. |
| **401 Unauthorized** | No | No | No | No | Fail-fast immediately. Surface authentication failure. |
| **403 Forbidden** | No | No | No | No | Fail-fast immediately. Surface RBAC authorization failure. |
| **404 Not Found** | No | No | No | No | Fail-fast immediately. Resource does not exist. |
| **409 Conflict** | No | No | No | No | Fail-fast immediately. Conflict / fingerprint mismatch. |
| **422 Unprocessable** | No | No | No | No | Fail-fast immediately. Validation failure. |
| **500 Internal Server Error** | Yes (max 3) | Yes (max 3) | Yes (max 3) | **NO** | Retry eligible only if safe/idempotent; fail-fast POST without key. |
| **502 Bad Gateway** | Yes (max 3) | Yes (max 3) | Yes (max 3) | **NO** | Upstream intermediate failure. Eligible with key. |
| **503 Service Unavailable** | Yes (max 3) | Yes (max 3) | Yes (max 3) | **NO** | Downstream saturated or booting. Backoff retry. |
| **504 Gateway Timeout** | Yes (max 3) | Yes (max 3) | Yes (max 3) | **NO** | Timeout upstream. Verify deadline before retrying. |
| **ConnectTimeoutException** | Yes (max 3) | Yes (max 3) | Yes (max 3) | Yes (max 2) | Safe to retry if connection never established (no data sent). |
| **SocketTimeoutException (Read)**| Yes (max 3) | Yes (max 3) | Yes (max 3) | **NO** | Data may have been processed; retrying POST without key risks duplicates. |

### 3.2 Exponential Backoff and Full Jitter Formula

The backoff duration for attempt $k \in \{1, 2, \dots, \text{maxAttempts}\}$ is computed as:
$$\text{BaseBackoff}(k) = \min\left(\text{maxBackoffInterval}, \text{initialInterval} \times \text{multiplier}^{(k-1)}\right)$$
$$\text{JitteredDelay}(k) = \text{BaseBackoff}(k) \times \text{UniformRandom}(0.75, 1.25)$$

**Default Parameters**:
- `initialInterval`: 100 ms
- `multiplier`: 2.0
- `maxBackoffInterval`: 2,000 ms
- `maxAttempts`: 3

Example progression:
- Attempt 1: $100 \text{ ms} \times [0.75, 1.25] \implies 75\text{--}125\text{ ms}$
- Attempt 2: $200 \text{ ms} \times [0.75, 1.25] \implies 150\text{--}250\text{ ms}$
- Attempt 3: $400 \text{ ms} \times [0.75, 1.25] \implies 300\text{--}500\text{ ms}$

---

## 4. Circuit Breaker Specification

### 4.1 State Machine Lifecycle

```mermaid
stateDiagram-v2
    [*] --> CLOSED: Service Boot

    CLOSED --> OPEN: Consecutive Failures >= failureThreshold (default: 5)
    note right of CLOSED
        All requests routed normally.
        Failures tracked in sliding window.
    end note

    OPEN --> HALF_OPEN: Elapsed Time >= openDuration (default: 15s)
    note right of OPEN
        Fast-fail all requests immediately.
        Route to Fallback if configured,
        or throw CircuitBreakerOpenException.
    end note

    HALF_OPEN --> CLOSED: Trial Requests Success Rate >= 100%
    HALF_OPEN --> OPEN: Any Trial Request Fails
    note right of HALF_OPEN
        Permit limited trial requests (e.g. 1 probe).
        Probes downstream health.
    end note
```

### 4.2 Circuit Breaker Configuration Parameters

| Parameter | Type | Default Value | Production Range | Description |
| :--- | :--- | :--- | :--- | :--- |
| `failureThreshold` | int | 5 | 3 – 10 | Number of consecutive or rate-based failures triggering transition to `OPEN`. |
| `openDuration` | Duration | 15 seconds | 5s – 60s | Duration the circuit remains `OPEN` before allowing trial requests in `HALF_OPEN`. |
| `permittedNumberOfCallsInHalfOpenState` | int | 1 | 1 – 3 | Number of probe calls evaluated in `HALF_OPEN` state. |
| `slidingWindowSize` | int | 10 | 10 – 50 | Number of recent calls evaluated for failure rate calculations. |

### 4.3 Fallback Execution Rules
1. **Zero Data Fabrication**: Fallbacks must never generate artificial IDs, mock payment confirmations, or false user permissions.
2. **Read Operations**: Safe read operations (e.g., job recommendations, public candidate profiles) return empty collections (`Collections.emptyList()`) or cached data marked with `X-Degraded-Mode: true`.
3. **State Mutating Operations**: Mutation calls (billing charge, candidate offer release, user deletion) fail fast with HTTP 503 (`SERVICE_UNAVAILABLE`) and structured RFC 7807 problem details:
   ```json
   {
     "type": "https://api.hyrrapp.com/errors/service-unavailable",
     "title": "Downstream Service Temporarily Unavailable",
     "status": 503,
     "detail": "Downstream billing-service is degraded and circuit breaker is OPEN. Please retry with your Idempotency-Key.",
     "instance": "/api/billing/checkout",
     "code": "CIRCUIT_BREAKER_OPEN",
     "targetService": "billing-service",
     "retryable": true
   }
   ```

---

## 5. Bulkhead Resource Isolation Specification

### 5.1 Architecture

```
                                      +-------------------------------+
                                      | Gateway / Worker Thread Pool  |
                                      +---------------+---------------+
                                                      |
                         +----------------------------+----------------------------+
                         |                                                         |
                         v                                                         v
         +-------------------------------+                         +-------------------------------+
         | Bulkhead: hyrrapp-jobs        |                         | Bulkhead: hyrrapp-billing     |
         | Max Concurrent Calls: 25      |                         | Max Concurrent Calls: 15      |
         | Max Wait: 250ms               |                         | Max Wait: 200ms               |
         +---------------+---------------+                         +---------------+---------------+
                         |                                                         |
                         v                                                         v
                 [Jobs Service]                                            [Billing Service]
```

### 5.2 Bulkhead Enforcement Matrix

| Dependency Service | Concurrency Permit Limit | Max Wait Duration | Behavior on Saturation |
| :--- | :--- | :--- | :--- |
| `hyrrapp-auth-service` | 50 permits | 150 ms | Reject with 429 Too Many Requests / 503 Service Unavailable |
| `hyrrapp-job-service` | 35 permits | 250 ms | Reject with `BulkheadFullException` $\to$ Gateway 503 |
| `hyrrapp-application-service` | 30 permits | 250 ms | Reject with `BulkheadFullException` $\to$ Gateway 503 |
| `hyrrapp-billing-service` | 15 permits | 200 ms | Reject with `BulkheadFullException` $\to$ Gateway 503 |
| `hyrrapp-notification-service` | 20 permits | 500 ms | Asynchronous queue fallback or deferred retry |

