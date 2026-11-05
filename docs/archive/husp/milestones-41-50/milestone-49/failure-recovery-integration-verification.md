# Hirr Unified Search Platform (HUSP) — Module 49: Failure Recovery and Resilience Integration

## 1. Resilience Architecture Overview
Module 48 established fine-grained fault isolation, circuit breakers, bounded retries, and bulkheads for HUSP search operations. In Module 49, these components are verified end-to-end within the multi-domain search execution flow.

```
Incoming Unified Search Request
              │
              ▼
   [UnifiedSearchExecutionPort]
              │
    ┌─────────┴─────────┐
    ▼                   ▼
Domain: JOB       Domain: CANDIDATE
    │                   │
[CircuitBreaker]    [CircuitBreaker]
(HEALTHY)           (OPEN / FAILING)
    │                   │
    ▼                   ▼
OpenSearch OK       Fast-Fail / Safe Empty
Score: 0.92         Outcome: PARTIAL_FAILURE
    │                   │
    └─────────┬─────────┘
              ▼
[Composite Response Formatter]
ExecutionStatus: "PARTIAL_SUCCESS"
PartialResults: true
TotalCount: 15 (Jobs returned; candidate failure isolated)
```

---

## 2. Key Resilience Mechanics Verified

### 2.1 Fault Isolation Across Heterogeneous Domains
When a caller requests a multi-domain search (e.g. `["job", "candidate"]`), the retrieval operations execute with independent fault boundaries.
If the candidate index is experiencing transient failures or its circuit breaker is OPEN:
- The `JOB` domain search continues and completes normally.
- The `CANDIDATE` domain fails gracefully and records its domain outcome as `CIRCUIT_BREAKER_OPEN` or `FAILED`.
- The overall API response returns **HTTP 200 OK** with:
  - `executionStatus: "PARTIAL_SUCCESS"`
  - `partialResults: true`
  - `domainOutcomes: { "job": "SUCCESS", "candidate": "CIRCUIT_BREAKER_OPEN" }`
- **Critical Architectural Guarantee**: The platform never fails the entire search request due to an isolated single-domain failure.

### 2.2 Bounded Retries with Jittered Exponential Backoff
- Transient network drops, socket timeouts, and OpenSearch HTTP 503 Service Unavailable responses trigger `SearchRetryExecutor`.
- Operations retry up to a bounded limit of 3 attempts with exponential backoff (initial delay 50ms, multiplier 2.0, max delay 500ms) with randomized jitter.
- Non-retryable errors (e.g. HTTP 400 Bad Request, Lucene syntax errors, permission denied 403) fail immediately without retry.

### 2.3 Bulkhead Concurrency Protection
- Search retrieval tasks are bounded by `SearchBulkhead` with max 50 concurrent active requests and bounded queue capacity.
- Load spikes exceeding capacity throw `BulkheadCapacityExceededException`, protecting cluster CPU and memory from cascading exhaustion.

