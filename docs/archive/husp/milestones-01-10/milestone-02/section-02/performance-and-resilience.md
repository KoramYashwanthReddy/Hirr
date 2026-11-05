# Hirr Unified Search Platform (HUSP) — Module 02: Performance & Resilience Architecture

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_PERFORMANCE_AND_RESILIENCE.md`

---

## 2. Performance Engineering & Bounded Computation Principles

Search platforms are susceptible to cascading failures caused by unbounded queries, massive deep paging, and runaway regex evaluation. HUSP enforces strict computational boundaries across all execution layers:

```
+----------------------------------------------------------------------------------------------------+
|                                    BOUNDED EXECUTION LIMITS                                        |
+----------------------------------------------------------------------------------------------------+
|  1. QUERY STRING BOUNDS   | Max 255 characters. Leading wildcards (*term, ?term) stripped.         |
|  2. CLAUSE BOUNDS         | Max 1024 boolean query clauses per request.                             |
|  3. RESULT PAGE SIZE      | Default 20, strictly capped at Max 100 results per page.               |
|  4. DEEP PAGING WINDOW    | Offset paging capped at 10,000 results (max_result_window).            |
|  5. TIMEOUT BUDGETS       | Search Service execution timeout: 3,000ms. OpenSearch socket: 3,000ms. |
|  6. RATE LIMITING         | 100 RPM global search; 20 RPM talent discovery (Token Bucket).         |
+----------------------------------------------------------------------------------------------------+
```

---

## 3. Resilience Architecture & Failure Modes

HUSP incorporates five foundational resilience patterns to ensure high availability:

```mermaid
graph TD
    A[Inbound Client Search Query] --> B[API Gateway Rate Limiter]
    B -->|Passed| C[Redis Query Cache Lookup]
    B -->|Exceeded| D[HTTP 429 Too Many Requests]
    C -->|Cache Hit| E[Return Cached Payload in <10ms]
    C -->|Cache Miss| F[Resilience4j Circuit Breaker]
    
    F -->|Circuit CLOSED| G[OpenSearch 2.x Cluster]
    G -->|Success| H[Return OpenSearch Results]
    G -->|Timeout / 5xx| I[Record Metric & Trip Breaker]
    
    F -->|Circuit OPEN / Timeout| J[LocalProjectionSearchEngine Fallback]
    I --> J
    J --> K[Query Relational Projection Tables]
    K --> L[Return Fallback Results with Degraded Header]
```

### 3.1 Failure Mode & Effects Analysis (FMEA)

| Failure Scenario | Detection Mechanism | Primary Mitigation | Secondary Fallback | End-User Experience |
|---|---|---|---|---|
| **OpenSearch Node Outage** | Connection refused / Socket timeout (>3,000ms) | Resilience4j Circuit Breaker transitions to `OPEN` state. | Queries route to `LocalProjectionSearchEngine` via relational projections. | Search succeeds with minor relevance degradation; header `X-Search-Degraded: true`. |
| **Redis Cache Outage** | Lettuce connection timeout (>2,000ms) | **Fail-Open**: Cache boundary logs warning and bypasses cache lookup. | Queries execute directly against OpenSearch cluster. | Search queries succeed with standard OpenSearch latency (<50ms). |
| **Kafka Broker Downtime** | Kafka consumer disconnect / heartbeat timeout | Consumer pauses partition consumption and initiates exponential retry. | Outbox events accumulate safely in PostgreSQL `search_outbox_events`. | Search remains fully operational for reads; index updates lag until Kafka recovers. |
| **High Search Load Spike** | Gateway thread pool saturation / high CPU | Gateway token-bucket rate limiter throttles excessive requests. | Top queries served instantly from Redis cache without touching OpenSearch. | Excessive requests receive HTTP 429 with `Retry-After: 60`. Core services unaffected. |
| **Poison-Pill Ingestion Event** | Unparseable JSON payload in Kafka topic | Deserialization error caught in `SearchEventConsumer`. | Event routed to Dead-Letter Queue (`search-dlq-events`) after 3 retries. | Normal consumer partition progression unblocked; error alerted in Prometheus. |

---

## 4. Connection Management & Thread Pool Allocation

1. **HikariCP Connection Pool (PostgreSQL)**:
   - `maximum-pool-size: 20`, `minimum-idle: 5`.
   - `connection-timeout: 30000ms`, `idle-timeout: 300000ms`.
2. **Lettuce Connection Pool (Redis)**:
   - `max-active: 16`, `max-idle: 8`, `min-idle: 2`.
   - `max-wait: 2000ms`, `timeout: 2000ms`.
3. **OpenSearch REST Client Pool**:
   - `max-connections: 100`, `max-connections-per-route: 30`.
   - `connection-timeout: 3000ms`, `socket-timeout: 3000ms`.
4. **Asynchronous Ingestion Worker Pool**:
   - Core Pool: 4 threads, Max Pool: 16 threads.
   - Bounded Queue Capacity: 1,000 tasks with `CallerRunsPolicy` under overload.

---

## 5. Proposed Latency & Throughput Targets

*(Note: These figures represent initial architectural engineering targets requiring empirical validation during Module 45 benchmark testing)*

* **Autocomplete Suggestion Latency**: p95 <= 25 ms, p99 <= 50 ms.
* **Cached Search Query Latency**: p95 <= 10 ms, p99 <= 20 ms.
* **Cold OpenSearch Query Latency**: p95 <= 60 ms, p99 <= 150 ms.
* **End-to-End Ingestion Synchronization Lag**: p95 <= 1,500 ms, p99 <= 2,000 ms.
* **Target Concurrency Baseline**: 500 concurrent queries/second with zero dropped requests.

