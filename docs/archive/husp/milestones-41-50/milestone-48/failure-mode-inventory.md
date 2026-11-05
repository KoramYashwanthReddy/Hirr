# HUSP Module 48 — Failure Mode Inventory and Classification

## 1. Overview

This document establishes the exhaustive failure mode inventory for the Hirr Unified Search Platform (HUSP). Every possible system, network, database, engine, and client error is classified into deterministic categories to govern retry behavior, circuit breaking, fallback routing, and user-facing error contracts.

---

## 2. Failure Mode Classification Matrix

| Failure Mode / Exception | Originating Layer | Category | Retryable? | Permanent? | HTTP Code | Telemetry Metric Category | Recovery / Handling Policy |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`SocketTimeoutException`** | OpenSearch / Network | `TRANSIENT_NETWORK_TIMEOUT` | **Yes** (Idempotent) | No | 503 | `timeout` | Exponential backoff with jitter up to maxAttempts; fallback to degraded/partial |
| **`ConnectException`** | OpenSearch / Redis | `TRANSIENT_CONNECTION_REFUSED` | **Yes** | No | 503 | `connection_refused` | Backoff retry; trip circuit breaker if consecutive failures exceed threshold |
| **`OpenSearchException` (429/503)** | OpenSearch Cluster | `TRANSIENT_RESOURCE_BUSY` | **Yes** | No | 503 | `dependency_unavailable` | Decorrelated jitter backoff; honor Retry-After if provided; fallback to local projection |
| **`OpenSearchException` (400)** | OpenSearch Query | `PERMANENT_VALIDATION_ERROR` | **No** | **Yes** | 400 | `invalid_request` | Log error; quarantine if ingestion; reject if query syntax invalid |
| **`OpenSearchException` (404)** | OpenSearch Doc / Alias | `PERMANENT_RESOURCE_NOT_FOUND` | **No** | **Yes** | 404 | `invalid_request` | Treat as absent / converged deletion; do not retry |
| **`SearchRequestValidationException`** | Search API Controller | `PERMANENT_VALIDATION_ERROR` | **No** | **Yes** | 400 | `invalid_request` | Immediately return 400 Bad Request; zero retries |
| **`MethodArgumentNotValidException`** | Spring MVC Validation | `PERMANENT_VALIDATION_ERROR` | **No** | **Yes** | 400 | `invalid_request` | Immediately return 400 Bad Request with field errors; zero retries |
| **`IllegalArgumentException`** | Query Normalization | `PERMANENT_VALIDATION_ERROR` | **No** | **Yes** | 400 | `invalid_request` | Return 400 Bad Request; zero retries |
| **`AccessDeniedException`** | Security Filter / RBAC | `PERMANENT_AUTHORIZATION_DENIED` | **No** | **Yes** | 403 | `authorization_denied` | Immediately return 403 Forbidden; never swallow as partial result |
| **`ResourceNotFoundException`** | Persistence / Admin | `PERMANENT_RESOURCE_NOT_FOUND` | **No** | **Yes** | 404 | `invalid_request` | Return 404 Not Found; zero retries |
| **`CircuitBreakerOpenException`** | Search Circuit Breaker | `CIRCUIT_BREAKER_OPEN` | **No** (Fast-fail) | No | 503 | `circuit_open` | Fast-fail immediately; route to fallback or return partial results |
| **`BulkheadCapacityExceededException`** | Search Bulkhead | `BULKHEAD_CAPACITY_EXCEEDED` | **No** (Fast-fail) | No | 503 | `bulkhead_rejected` | Fast-fail immediately to protect thread pool; return 503 Service Unavailable |
| **`RedisConnectionFailureException`** | Redis L2 Cache | `TRANSIENT_CONNECTION_REFUSED` | N/A (Internal) | No | 200 (Degraded) | `cache_error` | Non-blocking bypass: fall through to L1 / database without failing request |
| **`MalformedJsonException`** | Kafka Ingestion Worker | `PERMANENT_DATA_CORRUPTION` | **No** | **Yes** | N/A (Kafka) | `quarantined_poison` | Quarantine to Dead-Letter Topic (`.dlt`); commit offset to prevent consumer stall |
| **`SQLTransientException`** | PostgreSQL / HikariCP | `TRANSIENT_RESOURCE_BUSY` | **Yes** (Idempotent read) | No | 503 | `dependency_unavailable` | Short bounded backoff retry; return 503 if pool exhausted |

---

## 3. Strict Non-Retryable Invariants

1. **Client Errors (HTTP 4xx)**:
   - Request parameter validation failures, malformed JSON, and out-of-bounds pagination are deterministic. Retrying will never change the outcome and wastes system capacity.
   - Any attempt to retry `SearchRequestValidationException` or `IllegalArgumentException` is strictly prohibited.
2. **Authorization & Tenant Boundary Violations (HTTP 403)**:
   - Security rejections (`AccessDeniedException`) must terminate execution immediately.
   - Security rejections must NEVER be swallowed, retried, or converted into false partial results (`PARTIAL_SUCCESS`).
3. **Kafka Poison Pills**:
   - Schema mismatches, missing required headers (`eventId`, `tenantId`, `aggregateType`), or unparseable JSON must be routed to `.dlt` dead-letter queue.
   - Infinite redelivery loops on poison pills are strictly prevented.

---

## 4. Bounded Transient Retry Invariants

1. **Idempotency Requirement**:
   - Only idempotent operations (read-only search queries, deterministic index upserts by ID, and tombstoned deletions) may be retried.
   - Non-idempotent operations must never be automatically retried without a unique idempotency key.
2. **Cumulative Orchestration Deadline**:
   - Retries are bound by an overall budget ceiling (`totalBudgetMs`). If remaining time is less than the calculated backoff, the retry is aborted to prevent client timeout.
3. **Randomized Full Jitter**:
   - Every retry backoff incorporates randomized jitter (+/- 25%) to eliminate phase alignment and avoid thundering herd retry storms against downstream dependencies.

