# HUSP Module 48 — Known Gaps, Limitations, and Blockers

## 1. Executive Summary

In adherence to strict engineering truthfulness, this document details verified operational limitations, environmental assumptions, and deferred capabilities discovered during the implementation and testing of **Module 48 — Search Failure Handling, Retry Policies, and Fault Isolation**.

---

## 2. Identified Limitations and Architectural Assumptions

### Limitation 1: Local In-Memory Circuit Breaker State
- **Description**: The `SearchCircuitBreaker` maintains state in JVM memory via `AtomicReference<CircuitBreakerState>` and atomic counters.
- **Impact**: In a multi-replica search service deployment, circuit breaker state is evaluated independently on each JVM pod. If one pod trips its circuit, sibling pods will still attempt calls until their own failure thresholds are reached.
- **Remediation**: For multi-replica production clusters, distributed state tracking via Redis or service mesh sidecars (e.g. Envoy / Istio) can be introduced if cluster-wide coordinated circuit tripping is required.

### Limitation 2: Static Bulkhead Capacity Limit
- **Description**: The `SearchBulkhead` concurrency ceiling (`maxConcurrentCalls = 50`) is statically configured via `hyrrapp.search.resilience.bulkhead.max-concurrent-calls`.
- **Impact**: Does not automatically autoscale permit limits based on fluctuating CPU or network socket availability.
- **Remediation**: Sufficient for predictable containerized deployments with horizontal pod autoscaling (HPA). Dynamic AIMD (Additive Increase / Multiplicative Decrease) concurrency limits can be evaluated in future operational phases.

### Limitation 3: Simulated External OpenSearch in Test Profile
- **Description**: In unit and integration test profiles (`application-test.yml`), OpenSearch is offline or simulated via test client overrides and `LocalProjectionSearchEngine`.
- **Impact**: End-to-end multi-node network partition testing relies on mock client exception injection (`SocketTimeoutException`, `ConnectException`) rather than live distributed network fault simulation (Chaos Mesh).
- **Remediation**: Full multi-node chaos injection belongs to staging environment integration suites.

---

## 3. Scope Boundaries & Roadmap Compliance

- **No Future Module Leaks**: All implementations strictly adhere to the boundaries of Module 48. Modules 49–60 (including End-to-End Integration, Cross-Role UI validation, Disaster Recovery, and Production Cutover) remain untouched.
- **Zero Blockers**: No architectural or dependency blockers prevent progression to **Module 49 — End-to-End Search Integration and Cross-Role Verification**.

