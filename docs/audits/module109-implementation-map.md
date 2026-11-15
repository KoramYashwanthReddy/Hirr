# HirrApp Module 109 — Performance Optimization, Concurrency Control & Scalability Verification
## Technical Implementation Map & Architecture Governance

---

### 1. Mandatory Repository Audit Matrix

| Area | Existing Capability | Verified Gap | Implementation Decision |
| :--- | :--- | :--- | :--- |
| **SLO Governance** | Metric counters and gauge reporting (Module 107) | Lacks formal latency percentiles (P50, P95, P99), error budget tracking, and configurable SLO definitions | Implement `support_performance_slos` table, SLO evaluation engine, and percentile threshold validation (`INV-PERF-01`) |
| **Query Optimization** | Spring Data JPA queries with default join behaviors | Potential N+1 queries when loading ticket classifications, tags, and history | Mandate selective DTO projections, entity fetch joins, and composite indexes (`INV-PERF-02`) |
| **Concurrency Control** | Default Hibernate transaction isolation | Potential concurrent overwrite anomalies when multiple agents edit tickets or escalate simultaneously | Enforce JPA `@Version` optimistic locking on mutable resources with explicit conflict detection (`INV-PERF-03`) |
| **Atomic Quotas & Idempotency** | In-memory token bucket and basic idempotency keys | Race conditions possible under parallel requests attempting duplicate quota consumption | Provide atomic check-and-set database transactions with unique idempotency ledger (`INV-PERF-04`) |
| **Thread & Pool Management** | Spring default `ThreadPoolTaskExecutor` | Risk of thread exhaustion and unbounded memory queues during traffic spikes | Enforce bounded queues, explicit maximum pool sizes, and rejection policies (`INV-PERF-05`) |
| **Cache Stampede** | RedisTemplate key/value caching | Cold cache misses on hot keys can trigger thundering herd database degradation | Implement single-flight lock coalescing and stale-while-revalidate fallbacks (`INV-PERF-06`) |
| **Scalability Benchmarking** | None | No integrated workload profiling (smoke, load, stress, spike, endurance) | Implement synthetic benchmark engine measuring RPS, P50/P95/P99 latency, CPU, and DB pool stats (`INV-PERF-08`) |
| **Security & RBAC** | `SupportSecurityEvaluator` (Module 108) | Lacks performance/scalability authorization and auditor mutation prevention | Implement `canViewPerformanceDashboard`, `canManagePerformanceSlo`, `canExecutePerformanceTesting` with auditor zero-mutation block (`INV-PERF-07`) |
| **Operational UI** | None | No administrative SRE performance console | Create `frontend/app/support-performance/` with real-time gauges, SLO breakdown, and benchmark runner |
| **Automated Tests** | Resilience tests (Module 108) | No end-to-end integration or acceptance suite for Module 109 | Build `Module109PerformanceManagementTest.java` and `module109-performance.test.mjs` |

---

### 2. Core Architectural Invariants (`INV-PERF-01` to `INV-PERF-08`)

1. **INV-PERF-01 (Bounded Latency & SLO Enforcement)**: Interactive read/write operations must satisfy strict latency percentiles ($P_{95} \le 200\,\text{ms}$, $P_{99} \le 500\,\text{ms}$; search $P_{95} \le 350\,\text{ms}$, $P_{99} \le 800\,\text{ms}$) with error rates $< 0.1\%$ across rolling measurement windows.
2. **INV-PERF-02 (Zero N+1 Queries & Projections)**: Relational entity reads must eliminate N+1 queries via batch fetching, entity graphs, or selective DTO projections, bounding total database round trips per HTTP request to $O(1)$.
3. **INV-PERF-03 (Optimistic Concurrency Invariants)**: Mutable entities must enforce JPA `@Version` optimistic locking. Stale concurrent updates must immediately fail fast with `OptimisticLockingFailureException`, preventing dirty overwrites.
4. **INV-PERF-04 (Atomic Quota & Idempotent Operations)**: Quota deductions and critical state mutations must execute atomically via conditional check-and-set updates (`WHERE available >= consumed`) and unique idempotency ledgers, preventing double deduction or execution.
5. **INV-PERF-05 (Bounded Queue & Thread Pool Governance)**: Thread pools must enforce explicit core/max bounds and bounded queue capacities. Unbounded task queues are strictly prohibited to prevent JVM out-of-memory errors.
6. **INV-PERF-06 (Cache Stampede Mitigation)**: High-frequency cached keys must utilize single-flight mutex locking or stale-while-revalidate strategies to prevent dogpiling on the underlying database during cache expirations.
7. **INV-PERF-07 (Auditor Zero-Mutation Guard)**: Support auditors (`ROLE_SUPPORT_AUDITOR`, `ROLE_SUPPORT_QUALITY_AUDITOR`) retain read-only visibility into benchmarks and SLOs; operational mutations (running stress tests, updating SLO thresholds) are strictly rejected.
8. **INV-PERF-08 (Immutable Scalability & Benchmark Telemetry)**: All synthetic benchmark runs, concurrency stress tests, and SLO breaches must be recorded with correlation IDs, execution durations, and low-cardinality performance metrics.

---

### 3. Database Schema Design (Flyway Migration V295_23)

- `support_performance_slos`: Configurable Service Level Objectives per endpoint pattern and category (median, P95, P99, error rate).
- `support_performance_benchmarks`: Historical workload test executions (smoke, load, stress, spike, endurance) capturing latency percentiles, throughput RPS, and system utilization.
- `support_concurrency_locks`: Optimistic locking ledger and atomic quota reservation coordinator for high-concurrency resources.

