# HUSP Module 46 — Performance Test Strategy

## 1. Objectives and Scope

The objective of HUSP Module 46 is to establish an automated, reproducible performance, capacity, and resilience testing framework for the Hirr Unified Search Platform.

This strategy covers:
1. Baseline latency percentiles (Median, P90, P95, P99) across simple, multi-field, and unified queries.
2. Cold vs. warm cache hit performance.
3. High concurrency stress (15+ concurrent virtual worker threads, bursts up to 75 requests).
4. Cross-tenant isolation verification under maximum concurrency.
5. Cache stampede protection.
6. Search and background ingestion workload interference.
7. Resilience and failure-injection (OpenSearch down, OpenSearch socket timeout, Redis down, anti-resurrection tombstone enforcement).
8. Standalone load testing automation via CLI runner (`performance-tests/husp/module-46/load-test-runner.mjs`).

---

## 2. Test Environments and Grounding

### 2.1 Environmental Boundaries
Tests are categorized into two tiers:
* **Tier 1: In-Process Regression Suites (JUnit 5 + SpringBootTest)**
  - Executed during Maven build (`mvnw test`).
  - Hermetic, deterministic, using bounded test databases (H2 / local PostgreSQL projection schemas) and simulated/mocked remote clusters.
  - Zero uncontrolled production impact.
* **Tier 2: Standalone HTTP Load Test Runner (`load-test-runner.mjs`)**
  - Executed against deployed local or staging environments.
  - Configurable concurrency, warmup periods, duration, and query mixes.
  - Generates real-time percentiles and throughput metrics.

### 2.2 Safety and Resource Limits
* **Maximum Result Window**: Strict limit of 10,000 matches.
* **Maximum Page Size**: Strict limit of 50 records per page.
* **Connection Pool Bounds**: HikariCP maximum pool size bounded to 10 connections.
* **Memory Bounds**: JVM heap capped to prevent unbounded allocation spikes during large facet or multi-domain blended retrieval.

---

## 3. Workload Profiles and Query Corpus

| Workload ID | Profile Description | Endpoint / Method | Target Dataset Characteristics |
| :--- | :--- | :--- | :--- |
| **WL-01** | Simple Text Match | `GET /api/v1/search/jobs?q=Engineer` | Single token, unweighted match |
| **WL-02** | Multi-Field Filtered | `GET /api/v1/search/jobs?q=Java&location=Remote&experienceLevel=SENIOR_LEVEL&salaryMin=120000` | Multi-token, multi-attribute filter criteria |
| **WL-03** | Cold vs Warm Cache | `GET /api/v1/search/facets` | Facet aggregation cache evaluation |
| **WL-04** | Deep Pagination | `GET /api/v1/search/jobs?q=Engineer&page=4&size=20` | Offset evaluation and memory scan |
| **WL-05** | Unified Search Orchestration | `POST /api/v1/search` | Multi-domain validation, planning, execution, and hit blending |
| **WL-06** | Autocomplete Prefix | `GET /api/v1/search/autocomplete?prefix=eng` | Sub-50ms prefix matching |
| **WL-07** | Concurrent Bursts | 15 concurrent threads, 75 requests | Throughput and race condition inspection |
| **WL-08** | Interleaved Ingestion | 30 search threads concurrent with 10 background DB updates | Indexing/search interference and data consistency |

---

## 4. Concurrency and Capacity Metrics

* **Latency Percentiles**:
  - Median (P50)
  - 90th Percentile (P90)
  - 95th Percentile (P95)
  - 99th Percentile (P99)
* **Throughput**: Sustained requests per second (req/sec).
* **Cache Efficiency**: Hit ratio, warm lookup latency reduction factor.
* **Error Rate**: Target < 0.1% under normal capacity; graceful degradation under simulated dependency outages.
* **Tenant Isolation Invariant**: Zero leakage of company-scoped records across concurrent requests belonging to different tenants.

---

## 5. Resilience Scenarios and Chaos Injection

1. **Scenario R1: OpenSearch Complete Outage**:
   - Verify that when OpenSearch is offline or unconfigured, search requests are transparently fulfilled via `LocalProjectionSearchEngine` without client-facing errors.
2. **Scenario R2: OpenSearch Socket Timeout**:
   - Inject `SocketTimeoutException` using mock client override; verify `SearchOperationMetrics` categorizes error under `errors.timeout` and system remains stable.
3. **Scenario R3: Redis Cluster Failure**:
   - Inject connection timeout into Redis template; verify `SearchCacheHealthIndicator` transitions to `UP / DEGRADED / L1_LOCAL_FALLBACK` without failing incoming searches.
4. **Scenario R4: Anti-Resurrection Tombstone Protection**:
   - Verify that deleted entities recorded in `SearchTombstoneRepository` reject stale indexing updates and never reappear in subsequent searches.
5. **Scenario R5: Composite Health Indicator Reporting**:
   - Verify non-blocking status reporting through `SearchPlatformHealthIndicator`.

