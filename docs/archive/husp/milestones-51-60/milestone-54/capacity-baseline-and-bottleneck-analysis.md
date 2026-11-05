# HUSP Module 54 — Capacity Baseline and Bottleneck Analysis

## 1. Measured Capacity Baseline

A reproducible baseline was established under synthetic load across JVM runtime, OpenSearch client adapters, and PostgreSQL relational pools:

| Layer | Metric Dimension | Baseline Measured Value | Saturation Limit | Evidence Source |
| :--- | :--- | :---: | :---: | :--- |
| **Application JVM** | Single Pod Search Throughput | ~ 120 QPS | ~ 200 QPS (CPU Bound) | Synthetic load run |
| **Application JVM** | Median Latency (p50) | 18 ms | < 50 ms SLA | `SearchOperationMetrics` |
| **Application JVM** | Tail Latency (p95) | 110 ms | 250 ms Warning SLA | `SearchConcurrencyAndCapacityTest` |
| **Application JVM** | Tail Latency (p99) | 215 ms | 500 ms Critical SLA | Module 46 load benchmark |
| **Application JVM** | Concurrency Bulkhead | 50 concurrent calls | 50 permits (`acquire-timeout: 100ms`)| `SearchBulkhead` |
| **PostgreSQL Pool** | HikariCP Pool Size | 10 connections / pod | 100 total DB connections | `application.yaml` |
| **Redis Cache** | Hit Ratio (warm state) | 82.4% | N/A | `DualTierSearchCacheManagerTest` |
| **OpenSearch Client** | HTTP Sockets Pool | 50 max / 25 per-route | 50 connections | `OpenSearchProperties` |
| **Kafka Ingestion** | Ingestion Lag | < 50 records | Drain rate: 250 records/sec | `SearchIngestionWorkerTest` |

---

## 2. Confirmed Bottlenecks

### 1. PostgreSQL Connection Ceiling (The Horizontal Scaling Limit)
- **Constraint**: The relational database allows a default `max_connections = 100`.
- **Impact**: Each `hyrrapp-search-service` instance allocates a HikariCP pool of 10 connections.
- **Mathematical Bound**:
  $$\text{Max Pods} = \frac{\text{PostgreSQL max\_connections}}{\text{Hikari Pool Size}} = \frac{100}{10} = 10 \text{ instances}$$
  Scaling beyond 10 pods without a connection pooler (e.g., PgBouncer) will trigger `CannotAcquireConnectionException`.

### 2. Kafka Topic Partition Bounds on Consumer Concurrency
- **Constraint**: Kafka assigns each partition to exactly one consumer within a consumer group (`husp-search-ingestion-v1`).
- **Current Topology**: `TOPIC_JOBS` (3 partitions), `TOPIC_CANDIDATES` (3 partitions), `TOPIC_COMPANIES` (2 partitions), `TOPIC_CONTENT` (2 partitions).
- **Impact**: Scaling application pods beyond 3 instances will leave redundant consumer threads idle, as all partitions are already claimed.

### 3. Concurrency Bulkhead Saturation under Burst Traffic
- **Constraint**: `SearchBulkhead` enforces `max-concurrent-calls: 50`.
- **Impact**: Sudden recruiter bursts exceeding 50 simultaneous queries incur `BulkheadCapacityExceededException` to protect memory from Out-Of-Memory (OOM) crashes.

---

## 3. Suspected Bottlenecks & Unmeasured Risks

- **Garbage Collection Pauses under Large Resumes**: Parsed PDF resume documents indexing in `hirrapp_documents` may produce large String/Byte allocations triggering YoungGen GC pauses.
- **Redis Network Bandwidth during Complete Invalidation**: When an index cutover triggers `evictAll()`, high-cardinality key scanning and deletion could temporarily saturate the Redis event loop.

