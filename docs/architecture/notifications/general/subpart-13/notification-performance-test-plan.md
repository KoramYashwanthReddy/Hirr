# Notification Performance Test Plan (Module 40)

## 1. Test Objectives & Provisional Service-Level Indicators (SLIs)
The goal of this performance testing plan is to evaluate the throughput, latency percentiles (p50, p90, p95, p99), connection pool stability, idempotency deduplication, and multi-tenant isolation under concurrent workloads.

### Provisional Engineering Targets
* **Notification Ingestion Throughput**: >= 50 operations/sec.
* **Notification Ingestion Latency (p95)**: < 250 ms.
* **Cached Unread Count Retrieval (p95)**: < 25 ms.
* **Decision Engine Throughput**: >= 50 operations/sec.
* **Error Rate under Sustained Concurrency**: 0.00%.
* **Database Connection Leaks / Exhaustion**: 0 instances.
* **Cross-Tenant Data Leakage**: 0 instances.

## 2. Test Workload Scenarios

### Workload 1: Baseline Smoke Load
- **Objective**: Warm up JVM, classloader, JIT compiler, and connection pools.
- **Volume**: 1 request, single-threaded.
- **Success Criteria**: 0 errors, response payload validated.

### Workload 2: High-Throughput Notification Creation
- **Objective**: Measure concurrent ingestion of multi-channel notification commands.
- **Volume**: 100 requests across 8 concurrent worker threads.
- **Assertions**: Throughput > 20 ops/sec, p95 latency < 500 ms, 0 failures.

### Workload 3: Concurrent Idempotency & Deduplication Stress
- **Objective**: Simulate thundering herd condition where 50 concurrent threads submit the exact same idempotency key simultaneously.
- **Assertions**: Exactly 1 database insert executed; remaining 49 threads receive the authoritative cached response with zero corrupted duplicate rows.

### Workload 4: High-Concurrency Unread Count & Cache-Aside Retrieval
- **Objective**: Measure cache hit performance and query latency for user unread counts.
- **Volume**: 200 concurrent read operations across 8 worker threads.
- **Assertions**: p95 latency < 100 ms, 0 errors.

### Workload 5: Multi-Tenant Data Isolation Under Concurrent Load
- **Objective**: Verify that high-concurrency requests interleaved between Tenant 10, Tenant 20, and Tenant 30 maintain strict tenant segregation.
- **Volume**: 90 total requests (30 per tenant) executed concurrently.
- **Assertions**: 0 instances of cross-tenant data access or contamination.

### Workload 6: Decision Engine Evaluation Throughput
- **Objective**: Benchmark deterministic priority assignment, channel selection, and quiet-hours evaluation under load.
- **Volume**: 150 evaluations across alternating user profiles (normal vs. quiet hours active).
- **Assertions**: Throughput > 50 ops/sec, 100% deterministic quiet-hours deferrals.

### Workload 7: Real-Time SSE Ticket Concurrency & Uniqueness
- **Objective**: Measure short-lived stream ticket generation under concurrent user logins.
- **Volume**: 100 concurrent ticket requests.
- **Assertions**: 100 unique UUID tickets generated, 0 failures.

### Workload 8: Connection Pool Saturation & Graceful Resource Recovery
- **Objective**: Saturate database connection pool with 320 queries across 16 threads (oversubscribing default pool size).
- **Assertions**: 0 connection pool exhaustion errors, 0 deadlocks, clean connection return to pool.

## 3. Safety Controls
- **PostgreSQL Port**: Strictly maintained on port 5432.
- **Redis Safety**: Zero `FLUSHALL` or `FLUSHDB` commands.
- **Email Dispatch**: External dispatch mocked/disabled; zero real emails transmitted.

