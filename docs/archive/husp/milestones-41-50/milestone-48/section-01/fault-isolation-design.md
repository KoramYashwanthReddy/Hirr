# HUSP Module 48 — Fault Isolation and Circuit Breaker Design

## 1. Executive Summary

Fault isolation ensures that failures in a single subsystem or downstream dependency do not cascade across the entire platform. This document specifies the design and implementation of:
1. **`SearchCircuitBreaker`**: Finite-state machine protecting downstream search clusters from overload during live outages.
2. **`SearchBulkhead`**: Concurrency isolator preventing external API saturation from exhausting JVM worker threads.
3. **Domain Isolation**: Multi-domain search architecture in `DefaultUnifiedSearchExecutionAdapter` guaranteeing that a slow or failing domain (e.g. Document) never takes down healthy domains (e.g. Job or Company).

---

## 2. Circuit Breaker State Machine & Transitions

The `SearchCircuitBreaker` operates according to three formal lifecycle states:

```mermaid
stateDiagram-v2
    [*] --> CLOSED : Service Initialization
    CLOSED --> OPEN : Consecutive Failures >= 5 OR<br/>Failure Rate >= 50% (min 5 calls)
    OPEN --> HALF_OPEN : Cool-Down Reset Timeout Elapsed (10,000 ms)
    HALF_OPEN --> CLOSED : Canary Probes Succeed (3 consecutive calls)
    HALF_OPEN --> OPEN : Any Canary Probe Fails
```

### Detailed Transition Rules

1. **`CLOSED` (Normal Operation)**:
   - All search queries pass through directly to the downstream retrieval engine.
   - Successful calls reset consecutive failure counters.
   - If consecutive transient failures reach `consecutiveFailureThreshold` (default `5`) OR failure rate over the evaluation window meets `failureRateThresholdPercentage` (default `50.0%` with minimum `5` calls):
     - The circuit transitions to `OPEN`.
     - Timestamp `lastStateTransitionEpochMs` is recorded.
     - Telemetry metric `husp.search.circuit_breaker.transitions` is incremented.
2. **`OPEN` (Fast-Failing)**:
   - Invocations fail immediately with `CircuitBreakerOpenException` (HTTP 503) without placing network or thread load on the failing dependency.
   - If `System.currentTimeMillis() - lastStateTransitionEpochMs >= resetTimeoutMs` (default `10,000 ms`), the circuit automatically transitions to `HALF_OPEN`.
3. **`HALF_OPEN` (Canary Recovery Evaluation)**:
   - A bounded number of probe calls (`halfOpenPermittedCalls = 3`) are permitted to test downstream cluster recovery.
   - Calls beyond the probe limit are fast-failed.
   - If all permitted probe calls succeed, the circuit transitions back to `CLOSED` and full traffic is restored.
   - If any probe call fails, the circuit immediately reverts to `OPEN` and resets the cool-down timer.

### Critical Safety Invariant: Client Errors Never Degrade Circuit

Client validation failures (`SearchRequestValidationException`, `MethodArgumentNotValidException`, `BadRequestException`) and authorization denials (`AccessDeniedException`) represent valid system behavior and client-side faults.

Under `SearchCircuitBreaker.recordFailure(Throwable ex)`:
- `failureClassifier.isPermanent(ex)` is evaluated.
- If true, the error is ignored by the circuit breaker.
- Result: A wave of invalid search queries or unauthorized user attempts **cannot** trip the circuit breaker and will not deny service to legitimate search users.

---

## 3. Bulkhead Concurrency Limiter

The `SearchBulkhead` implements concurrency isolation using a bounded `Semaphore`:
- **Permit Allocation**: `maxConcurrentCalls = 50` (configurable via `hyrrapp.search.resilience.bulkhead.max-concurrent-calls`).
- **Acquisition Budget**: `acquireTimeoutMs = 100 ms`.
- **Rejection Policy**: If all permits are held and none become free within 100ms, the request is immediately rejected with `BulkheadCapacityExceededException` (HTTP 503).
- **Resource Hygiene**: Permits are always released in a `finally` block:
  ```java
  finally {
      if (bulkhead != null) {
          bulkhead.release();
      }
  }
  ```
- **Telemetry**: Rejections are recorded via `husp.search.bulkhead.rejections` and `errors.bulkhead_rejected`.

---

## 4. Multi-Domain Fault Isolation & Partial Result Contract

When multiple domains are searched simultaneously via `POST /api/v1/search`:
- Each domain executes within its own isolated `try-catch` boundary.
- If Domain A succeeds and Domain B fails/times out:
  - `status` is set to `PARTIAL_SUCCESS`.
  - `partialResults` is set to `true`.
  - Domain A results are returned in `categories` and blended in `blendedResults`.
  - Domain B status is clearly identified in `domainOutcomes[domain].state = FAILED` or `TIMED_OUT`.
- If **ALL** domains fail:
  - `SearchExecutionUnavailableException` (HTTP 503) is propagated.
  - The system **never** fabricates an empty 200 OK response on infrastructure failure.

