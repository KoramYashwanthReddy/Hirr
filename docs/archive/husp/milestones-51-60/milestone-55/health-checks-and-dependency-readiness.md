# Module 55 — Health Checks and Dependency Readiness Architecture

## 1. Distinction Between Liveness, Readiness, and Capability Health

A fundamental principle of enterprise SRE is isolating probe contracts:
1. **Liveness Probe (`/actuator/health/liveness`)**:
   - **Contract**: Is the JVM process deadlocked or fatally hung?
   - **Action upon failure**: Kubernetes restarts the pod container.
   - **Critical Rule**: **External dependency outages (e.g. OpenSearch down, Redis down) MUST NEVER fail the liveness probe.** Failing liveness during an external outage causes catastrophic cascading restart storms across all application instances.

2. **Readiness Probe (`/actuator/health/readiness`)**:
   - **Contract**: Can this specific pod accept incoming HTTP traffic from the load balancer?
   - **Action upon failure**: The load balancer temporarily routes traffic to healthy pods without restarting the container.
   - **Scope**: Evaluates local database connectivity (HikariCP) and core framework initialization.

3. **Composite Search Capability Health (`SearchPlatformHealthIndicator`)**:
   - **Contract**: Are all search subsystem dependencies (OpenSearch, Redis L2, Kafka CDC ingestion, projection database) operating at full fidelity?
   - **Status**: Returns `UP` or `DEGRADED`.
   - **Behavior**: If Redis is unreachable, the platform degrades to Caffeine L1 cache cleanly while maintaining search capability. If OpenSearch is temporarily unreachable, search queries fall back to projection databases where available.

---

## 2. Health Indicator Topology

| Health Indicator | Target Component | Timeout | Graceful Degradation Behavior |
|---|---|---|---|
| `db` (Spring Data JPA) | PostgreSQL Master | 2000 ms | Marks pod UNREADY; isolates from load balancer |
| `openSearchHealthIndicator` | OpenSearch Cluster | 3000 ms | Marks capability DEGRADED; triggers circuit breaker |
| `searchCacheHealthIndicator`| Redis Cluster | 1000 ms | Degrades to Caffeine L1 in-memory cache |
| `searchIngestionHealthIndicator`| Kafka CDC Consumer | 2000 ms | Logs lag warning; increments DLT counter |
| `searchPlatformHealthIndicator`| Composite Ecosystem | Evaluated | Aggregates all above into single status response |

---

## 3. Security and Secret Protection in Health Endpoints
- Actuator endpoints do not expose database connection strings, passwords, AWS/cloud tokens, or raw queries.
- Component details only surface high-level status flags (e.g. `UP`, `DOWN`, `DEGRADED`).

