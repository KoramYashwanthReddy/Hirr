# HUSP Module 46 — Resilience and Failure-Injection Test Results

## 1. Executive Summary

This deliverable reports the results of resilience and fault-injection testing performed by `SearchResilienceAndFailureInjectionTest`. The suite verifies that HUSP maintains continuous service availability, strict security boundaries, and anti-resurrection guarantees when backing dependencies (OpenSearch, Redis, or network connections) degrade or fail.

---

## 2. Fault Injection Scenario Results

| Scenario ID | Injected Fault Condition | Simulated Target | Expected Behavior | Observed Result | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **R1** | OpenSearch Completely Down / Offline | OpenSearch HTTP cluster endpoint | Fall back to `LocalProjectionSearchEngine` database queries | Search returned 100% valid results with zero 500 errors | **PASS** |
| **R2** | OpenSearch Socket Timeout (`Read timed out`) | `OpenSearchClient.search(...)` | Record `errors.timeout` metric, categorize error safely | Error caught, telemetry updated (`errors.timeout` >= 1), client protected | **PASS** |
| **R3** | Redis Cluster Network Disconnection | `RedisConnectionFactory.getConnection()` | Health transitions to `DEGRADED`, bypass to L1 cache | Cache health reports `UP (DEGRADED, L1_LOCAL_FALLBACK)`, search succeeds | **PASS** |
| **R4** | Anti-Resurrection Tombstone Injection | Authoritative entity deletion + replay attempt | Tombstone prevents stale update / re-indexing | Deleted entity excluded from search; stale re-indexing blocked | **PASS** |
| **R5** | Composite Platform Health Evaluation | Partial dependency degradation | Non-blocking health indicator returns `UP` | Health details correctly report `searchCapability: ACTIVE`, `opensearchIntegration: LOCAL_FALLBACK` | **PASS** |

---

## 3. Resilience Architectural Details

### 3.1 Fallback Pipeline Architecture
```
                         +-----------------------+
                         | Unified Search Client |
                         +-----------+-----------+
                                     |
                                     v
                        +-------------------------+
                        | GlobalSearchController  |
                        +------------+------------+
                                     |
                                     v
                       +---------------------------+
                       | Execution Planning Engine |
                       +-------------+-------------+
                                     |
                  +------------------+------------------+
                  |                                     |
                  v                                     v
         [OpenSearch Active?]                [OpenSearch Down/Slow?]
                  |                                     |
                  v                                     v
    +---------------------------+         +---------------------------+
    | Multi-Field OpenSearch    |         | LocalProjectionSearch     |
    | Retrieval Engine          |         | Engine (PostgreSQL Proj)  |
    +-------------+-------------+         +-------------+-------------+
                  | (Timeout/Error)                     |
                  +----------------> Fallback ---------->
                                                        |
                                                        v
                                          +---------------------------+
                                          | Valid Search Hits Return  |
                                          +---------------------------+
```

### 3.2 Anti-Resurrection Protection Under Failure
* When an entity (job requisition, candidate, company) is deleted via `SearchDataDeletionService.deleteEntity`:
  1. Authoritative record in PostgreSQL is marked deleted/erased.
  2. Local projection is removed.
  3. L1/L2 cache entries for that entity/tenant are invalidated.
  4. An immutable `SearchTombstone` is written to `SearchTombstoneRepository` with the entity version and timestamp.
* If a delayed Kafka event or out-of-order re-indexing worker attempts to re-index the deleted entity, `deletionService.isTombstoned` intercepts the event, preventing resurrection of deleted or private information.

