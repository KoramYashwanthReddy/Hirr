# MODULE 25 FAILURE TEST MATRIX
## Automated Deterministic Verification of Timeouts, Retries, Circuit Breakers & Bulkheads

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 25 of 50  
**Test Suite:** `Module25ResilienceImplementationTest.java`  
**Status:** PASS (15/15 Tests Passed)  

---

## 1. Test Scenario Execution Matrix

| Test ID | Scenario | Injected Failure | Expected Behavior | Actual Result | Status |
|---|---|---|---|---|---|
| **A1** | Socket timeout classification | `SocketTimeoutException` on GET | Classified as retry-eligible | `isRetryEligible(...) == true` | **PASS** |
| **A2** | Operation deadline budget | Downstream 503 with 50ms deadline & 100ms backoff | Halts retries when remaining budget < backoff | Exactly 1 attempt made; retries halted | **PASS** |
| **B1** | Transient 503 retry recovery | 503 on attempt 1, 200 on attempt 2 | Retries and succeeds on 2nd attempt; records metric | Returned SUCCESS_DATA; `internal.retries` == 1.0 | **PASS** |
| **B2** | Non-idempotent POST without key | 503 on POST with `hasIdempotencyKey=false` | Fails immediately on 1st attempt; zero retries | Exactly 1 attempt made; threw exception | **PASS** |
| **B3** | POST with Idempotency Key | 503 on POST with `hasIdempotencyKey=true` | Eligible for retry; completes max attempts | Exactly 2 attempts made | **PASS** |
| **B4** | Permanent 4xx client errors | 404 Not Found on GET | Fails immediately without retrying | Exactly 1 attempt made; never retried | **PASS** |
| **B5** | Max attempt enforcement | Persistent 502 Bad Gateway | Retries up to max configured attempts (3) and exhausts | Exactly 3 attempts made; threw exception | **PASS** |
| **C1** | Circuit tripping on failure threshold | 3 consecutive 500 Internal Server Errors | Tripping from CLOSED to OPEN; fast-fails subsequent calls | Circuit OPEN; supplier never invoked | **PASS** |
| **C2** | Business errors excluded | 404 Not Found and 400 Bad Request | Excluded from failure count; circuit remains CLOSED | Circuit CLOSED; consecutiveFailures == 0 | **PASS** |
| **C3** | Recovery through HALF_OPEN | 2 IOExceptions trip OPEN; wait 50ms; 2 probe successes | Transitions to HALF_OPEN after duration; recovers to CLOSED | Circuit recovered to CLOSED after 2 probes | **PASS** |
| **C4** | Probe failure re-trips circuit | 1 probe failure in HALF_OPEN | Single probe failure immediately re-trips circuit to OPEN | Circuit returned to OPEN immediately | **PASS** |
| **C5** | Circuit transition telemetry | 1 failure trips circuit to OPEN | Emits metric with `from_state=closed`, `to_state=open` | Metric count == 1.0 in SimpleMeterRegistry | **PASS** |
| **D1** | Bulkhead concurrency saturation | 2 permits saturated by active tasks; 3rd call arrives | Times out after 20ms and throws `BulkheadFullException` | Threw `BulkheadFullException`; released on complete | **PASS** |
| **E1** | Resilient executor degraded fallback | Circuit in OPEN state with fallback supplier provided | Executes fallback and records circuit rejection metric | Returned degraded fallback; rejection metric recorded | **PASS** |
| **E2** | Strict failure when no fallback | Circuit in OPEN state on billing POST without fallback | Explicitly rethrows `CircuitBreakerOpenException` | Threw `CircuitBreakerOpenException` | **PASS** |

---

## 2. Regression Test Results

| Test Suite | Module | Total Tests | Passed | Failures | Skipped | Status |
|---|---|---|---|---|---|---|
| `Module25ResilienceImplementationTest` | Module 25 | 15 | 15 | 0 | 0 | **PASS** |
| `Module24MetricsHealthAndSloTest` | Module 24 | 14 | 14 | 0 | 0 | **PASS** |
| `Module23DistributedTracingAndCorrelationTest` | Module 23 | 18 | 18 | 0 | 0 | **PASS** |
