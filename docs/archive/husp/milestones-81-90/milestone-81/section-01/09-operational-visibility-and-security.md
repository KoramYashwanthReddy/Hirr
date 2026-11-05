# HUSP Module 81: Operational Visibility and Security Governance

## 1. Super Admin Search Governance Integration

Module 81 surfaces full operational visibility directly within the Super Admin Search Governance UI (`/app/superadmin/search-governance/`):
* **Real-time Latency Metrics**: Visualizes p50, p75, p95, p99, average, and maximum latencies.
* **Dependency Latency Breakdown**: Color-coded progress bars displaying p95 latencies for PostgreSQL, OpenSearch, Redis, Ranking, Enrichment, and Application.
* **Interactive Query Complexity Analyzer**: Enables platform operators to test candidate search queries for AST depth and wildcards prior to production deployments.
* **Active Optimization Findings**: Displays severity-badged findings (`CRITICAL`, `WARNING`, `INFO`), observed issues, measured values, and verification methods.
* **Slow Query Inspector**: Tabulates recent queries exceeding the latency threshold (&ge; 200ms) with sanitized query fingerprints and primary bottleneck explanations.
* **Repeatable Benchmark Runner**: Executes before-and-after benchmark suites demonstrating latency and query-count improvements.

## 2. Security, Cardinality, and Privacy Safeguards

1. **Role-Based Access Control (RBAC)**:
   * Management endpoints (`/api/v1/search/performance-profiling/**`) require `SUPER_ADMIN`, `ADMIN`, `COMPANY_ADMIN`, or `RECRUITER` roles.
   * Updating profiler configuration requires platform administrator privileges.
2. **Cardinality & PII Protection**:
   * Stored queries are sanitized via regex patterns: `[a-zA-Z0-9_.+-]+@[a-zA-Z0-9-]+\.[a-zA-Z0-9-.]+` &rarr; `[REDACTED_EMAIL]`, `\b\d{10,12}\b` &rarr; `[REDACTED_PHONE]`.
   * Raw user tokens or authorization bearer tokens are excluded from all query logs.
3. **Bounded Memory Allocations**:
   * `profileRingBuffer` is bounded to 500 entries.
   * `slowQueryRingBuffer` is bounded to 100 entries.
   * Concurrent data structures (`ConcurrentLinkedDeque`, `AtomicLong`) prevent lock contention and memory leaks.

