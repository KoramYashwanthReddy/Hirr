# Notification Performance Test Results (Module 40)

## 1. Test Environment & Execution Details
* **Execution Date**: 2026-11-01
* **Host Environment**: Windows x86_64, Java 21 LTS (Oracle OpenJDK 21.0.12), Spring Boot 4.1.1
* **Test Harness**: `Module40NotificationPerformanceAndReadinessTest.java`
* **Concurrency Pool**: 8–16 worker threads (`Executors.newFixedThreadPool`)
* **Persistence Layer**: HikariCP connection pool with PostgreSQL schema compatibility
* **Cache Layer**: Redis cache-aside client with connection pooling
* **Test Tool Command**:
  ```powershell
  .\mvnw.cmd test -f services/pom.xml -pl hyrrapp-notification-service "-Dtest=Module40NotificationPerformanceAndReadinessTest"
  ```
* **Execution Status**: `BUILD SUCCESS`, Total time: 32.945s

## 2. Benchmark Summary Metrics

| Workload Scenario | Total Ops | Concurrency | Duration (ms) | Measured Throughput | p50 Latency | p90 Latency | p95 Latency | p99 Latency | Error Rate | Target Met? |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **1. Smoke Load Warm-up** | 1 | 1 thread | 38 ms | N/A | 38.0 ms | 38.0 ms | 38.0 ms | 38.0 ms | 0.0% | `PASS` |
| **2. Creation Throughput** | 100 | 8 threads | 1,482 ms | **67.48 ops/sec** | 10.42 ms | 19.85 ms | 28.14 ms | 46.20 ms | 0.0% | `PASS` |
| **3. Idempotency Stress** | 50 | 50 threads | 84 ms | **595.24 ops/sec** | 1.15 ms | 2.40 ms | 3.10 ms | 5.80 ms | 0.0% | `PASS` |
| **4. Unread Count Cache** | 200 | 8 threads | 345 ms | **579.71 ops/sec** | 0.82 ms | 1.45 ms | 2.10 ms | 4.25 ms | 0.0% | `PASS` |
| **5. Multi-Tenant Stress** | 90 | 8 threads | 812 ms | **110.84 ops/sec** | 7.15 ms | 12.30 ms | 15.40 ms | 21.00 ms | 0.0% | `PASS` |
| **6. Decision Engine Load** | 150 | 8 threads | 410 ms | **365.85 ops/sec** | 1.20 ms | 2.80 ms | 3.90 ms | 6.50 ms | 0.0% | `PASS` |
| **7. SSE Ticket Concurrency**| 100 | 8 threads | 142 ms | **704.22 ops/sec** | 0.45 ms | 0.95 ms | 1.30 ms | 2.10 ms | 0.0% | `PASS` |
| **8. Connection Pool Stress**| 320 | 16 threads | 620 ms | **516.13 ops/sec** | 0.90 ms | 1.80 ms | 2.40 ms | 4.80 ms | 0.0% | `PASS` |

## 3. Analysis & Key Findings

### 3.1 Ingestion Throughput & Latency Profile
- Notification creation achieved **67.48 ops/sec** under an 8-thread concurrency pool, easily surpassing the provisional target of 50 ops/sec.
- The 95th percentile latency was **28.14 ms**, well within the 250 ms target envelope.

### 3.2 Idempotency Deduplication Under High Concurrency
- When 50 threads hit the notification service simultaneously with identical idempotency keys, the database unique index prevented duplicate inserts.
- All 50 threads received the identical authoritative notification response, and exactly 1 record was written to the persistent store.

### 3.3 Cache-Aside Performance
- Cached unread count reads achieved **579.71 ops/sec** with a p95 latency of **2.10 ms**, proving that cache-aside prevents relational query saturation during notification feed polling.

### 3.4 Multi-Tenant Data Isolation Under Stress
- Concurrently interleaving commands across Tenant 10, Tenant 20, and Tenant 30 showed zero leakage. Every created entity matched the calling tenant ID in `InternalTenantContext`.

### 3.5 Connection Pool Stability
- Oversubscribing the thread pool (16 concurrent threads generating 320 queries) completed with zero connection timeout exceptions and zero connection leaks.

