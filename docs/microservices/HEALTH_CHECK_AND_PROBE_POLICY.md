# HEALTH CHECK AND PROBE POLICY
## Kubernetes Liveness, Readiness, and Dependency Probe Standards

**Module:** 24 — Metrics, Health & SLO Instrumentation  

---

### 1. Fundamental Probe Principles
In container orchestrators (such as Kubernetes), health probes fulfill two radically different operational responsibilities:
1. **Liveness Probe (`/actuator/health/liveness`):** Determines whether the JVM process is alive and making forward progress.
2. **Readiness Probe (`/actuator/health/readiness`):** Determines whether the container instance should receive user traffic.

### 2. The Liveness Safety Invariant (Anti-Restart Storm)
> [!CRITICAL]
> **A Liveness probe MUST NEVER depend on external infrastructure (PostgreSQL, Kafka, Redis, downstream APIs).**
> If an external database or broker has an outage and the liveness probe fails, Kubernetes will immediately restart all application containers simultaneously. When the containers reboot, they will all hammer the recovering database with startup connection floods, inducing a catastrophic cascading restart storm from which the cluster cannot recover.

HirrApp's `HyrrAppLivenessProbeIndicator` strictly monitors:
* Absence of JVM thread deadlocks (`ThreadMXBean.findDeadlockedThreads() == null`).
* Memory survival (catastrophic heap exhaustion threshold set to 98%).
* Continuous process uptime.

### 3. Readiness Probe Semantics
The readiness probe (`/actuator/health/readiness`) checks:
* Application context initialization is complete.
* Essential persistent store connectivity (PostgreSQL primary datasource) is reachable.
* Internal routing and event brokers are provisioned.

If PostgreSQL is temporarily down, the readiness probe transitions to `OUT_OF_SERVICE` or `DOWN`. The container is removed from the load balancer rotation, but the JVM remains alive and maintains state until the database recovers.

### 4. Dependency Degradation Policy

| Dependency | Classification | Failure Effect on Liveness | Failure Effect on Readiness | Fallback Behavior |
| :--- | :--- | :--- | :--- | :--- |
| **PostgreSQL** | Essential | **NONE (Process UP)** | Container removed from traffic | Readiness probe reports `DOWN`; incoming HTTP gets 503. |
| **Redis Cache** | Optional | **NONE (Process UP)** | **NONE (Container READY)** | Degrades to in-memory cache/rate-limiter (`IN_MEMORY_FALLBACK`). |
| **Kafka Broker** | Asynchronous | **NONE (Process UP)** | **NONE (Container READY)** | Outbox events accumulate safely in database outbox table. |
| **SMTP Mail** | Optional | **NONE (Process UP)** | **NONE (Container READY)** | Background email tasks retry with exponential backoff. |
