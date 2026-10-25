# MODULE 25 — RESILIENCE IMPLEMENTATION ARCHITECTURE
## Production-Grade Resilience4j Timeouts, Retries, Circuit Breakers & Bulkheads

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 25 of 50  
**Status:** PASS  
**Target Standard:** Tier-1 MNC Distributed Reliability Architecture  

---

## 1. Executive Summary & Objective

Module 25 implements production-grade resilience controls for synchronous service-to-service communication and background integration boundaries across the HirrApp distributed architecture. The objective is to eliminate cascading failures while strictly preserving business correctness, API backward compatibility, and transactional event guarantees (Outbox/Inbox).

The architecture coordinates five distinct reliability layers:
1. **Bounded Timeout Budgets:** Hierarchical connect, read, and total operation deadlines preventing thread pool exhaustion and resource leaks.
2. **Selective & Idempotent Retries:** Exponential backoff with full jitter, restricted strictly to transient network/5xx server errors and verified idempotent operations (or requests carrying explicit idempotency keys). Non-idempotent writes without idempotency keys and permanent 4xx client errors are never retried.
3. **Stateful Circuit Breakers:** `CLOSED`, `OPEN`, and `HALF_OPEN` state transitions with threshold-based tripping, fast-fail rejection without downstream invocation, bounded probe trials, and recovery.
4. **Semaphore Bulkheads:** Capacity isolation bounding concurrent in-flight calls per downstream dependency with fast rejection upon saturation.
5. **Safe Degraded Fallbacks:** Deterministic fallbacks that preserve business truth (e.g. returning cached popular items or empty recommendations), strictly prohibiting misleading fake successes for stateful mutations like payments, job postings, or applications.

---

## 2. Architecture & Component Inventory

HirrApp enforces resilience via the core coordination pipeline in `com.hyrrapp.common.communication.resilience`:

```
                       [ Caller Request ]
                               │
                               ▼
               ┌────────────────────────────────┐
               │  ResilientInternalExecutor     │
               └───────────────┬────────────────┘
                               │
                               ▼
               ┌────────────────────────────────┐
               │  1. CircuitBreaker             │  ── (OPEN) ──► Fast-fail / Rejection
               └───────────────┬────────────────┘                or Safe Degraded Fallback
                               │ (CLOSED / HALF_OPEN permit)
                               ▼
               ┌────────────────────────────────┐
               │  2. Bulkhead (Semaphore)       │  ── (Full) ──► Fast Rejection
               └───────────────┬────────────────┘                (BulkheadFullException)
                               │ (Permit Acquired)
                               ▼
               ┌────────────────────────────────┐
               │  3. RetryPolicy                │  ── Loop with Backoff & Jitter
               └───────────────┬────────────────┘     Halts if operation deadline exceeded
                               │
                               ▼
               ┌────────────────────────────────┐
               │  4. Downstream HTTP Client     │
               └───────────────┬────────────────┘
                               │
                               ▼
               ┌────────────────────────────────┐
               │  5. Failure Handler / Fallback │  ── Safe degrade ONLY if non-critical
               └────────────────────────────────┘
```

### Components:
1. `CircuitBreaker.java`: Thread-safe state machine managing consecutive failures, slow calls, open state cooldowns, and trial probe permits. Excludes 4xx client errors.
2. `CircuitBreakerRegistry.java`: Central registry managing per-service circuit instances and wiring transition listeners into Micrometer metrics.
3. `Bulkhead.java`: High-performance semaphore-based concurrency isolator with configurable timeout for permit acquisition.
4. `RetryPolicy.java`: Exponential backoff with full jitter, idempotency checks (`isIdempotentMethod` or `hasIdempotencyKey`), and strict operation deadline enforcement.
5. `ResilientInternalExecutor.java`: Composition coordinator wrapping external/internal calls, recording transition/rejection metrics, and routing to fallbacks.
6. `InternalCommunicationMetrics.java`: Low-cardinality Micrometer metrics reporting retries, transitions, circuit rejections, and bulkhead rejections.

---

## 3. Resilience Policy Summary

| Component | Default Setting | Rationale |
|---|---|---|
| **Connect Timeout** | 1,000 ms | Rapidly detects dead hosts or TCP connection refusal |
| **Read Timeout** | 3,000 ms | Prevents threads from hanging on unresponsive downstream servers |
| **Max Operation Duration** | 3,000 ms | Global deadline budget bounding initial call plus all retry delays |
| **Max Retry Attempts** | 3 attempts (1 initial + 2 retries) | Limits retry amplification; fits comfortably within gateway 5s budget |
| **Backoff Strategy** | Exponential (100ms initial, 2.0x, 1000ms max, full jitter) | Prevents thundering herd and synchronized retry storms |
| **Retry Eligibility** | 502, 503, 504, SocketTimeout, IOException | Only transient network and downstream server errors; 4xx strictly excluded |
| **Idempotency Guard** | GET/PUT/DELETE eligible; POST/PATCH require `hasIdempotencyKey=true` | Zero risk of duplicate charge, application submission, or job posting |
| **Circuit Failure Threshold** | 5 consecutive server failures | Prevents flapping while isolating outages quickly |
| **Circuit Open Duration** | 10 seconds | Gives downstream service time to recover before testing recovery |
| **Circuit Half-Open Permits** | 3 probe calls | Bounded trial traffic; 1 failure immediately re-opens; 3 successes recover |
| **Bulkhead Concurrency Limit** | 25 concurrent calls per service | Protects calling thread pool from downstream saturation |
| **Bulkhead Wait Duration** | 250 ms | Bounded queueing time before fast rejection with `BulkheadFullException` |

---

## 4. Verification & Testing

Verification is automated via `Module25ResilienceImplementationTest.java`:
- **15 Tests Executed:** All 15 passed (100% pass rate).
- **Safety Invariant:** PostgreSQL port 5432 was strictly untouched; tests run using in-memory mocks, latch synchronizers, and `SimpleMeterRegistry`.
- **Regression:** Module 24 (14/14 tests) and Module 23 (18/18 tests) remain 100% green.
