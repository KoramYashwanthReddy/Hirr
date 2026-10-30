# HirrApp Module 43: Health & Readiness Architecture

## 1. Architectural Philosophy & Decoupled Liveness

A fundamental reliability failure in microservice and enterprise monolith deployments is tight coupling between process liveness and external dependency health. When a database or cache suffers transient degradation, naive liveness probes report failure, prompting orchestrators (such as Kubernetes or systemd) to restart application containers. This causes:
1. Cascading crash loops.
2. Inability to drain transactions gracefully.
3. Amplified connection storms on the recovering database upon reboot.

In HirrApp, **Liveness** and **Readiness** are strictly decoupled per cloud-native standards.

---

## 2. Probe Specifications

### 2.1 Process Liveness Probe (`HyrrAppLivenessProbeIndicator`)
* **Endpoint:** `/actuator/health/liveness`
* **Trigger Condition for Failure:** Solely internal JVM fatal deadlock or catastrophic resource exhaustion (> 98% persistent heap exhaustion).
* **Dependency Isolation:** Decoupled from PostgreSQL, Redis, SMTP, and external HTTP integrations. Even if PostgreSQL is completely down, the liveness probe remains `UP`.
* **Security:** Returns boolean state `{"status":"UP"}` without internal memory addresses or environment variables.

### 2.2 Application Readiness Probe (`HyrrAppObservabilityHealthIndicator`)
* **Endpoint:** `/actuator/health/readiness`
* **Purpose:** Determines whether the application process is prepared to accept user traffic and execute business transactions.
* **Evaluated Dependencies:**
  * PostgreSQL primary database connectivity (via non-blocking connection borrow / lightweight query).
  * Cache subsystem state (evaluates Redis connectivity or healthy fallback to in-memory store).
* **Behavior on Failure:** Returns `DOWN` with HTTP 503, signaling ingress load balancers to halt traffic routing to this node until connectivity recovers.

### 2.3 Recruitment Subsystem Health Indicator (`RecruitmentSubsystemHealthIndicator`)
* **Actuator Key:** `/actuator/health` under `recruitmentSubsystem`
* **Evaluated Metrics:**
  * Accessibility of `job_postings` and `job_applications` tables.
  * Transactional Outbox backlog depth (`outbox_events` count with status `PENDING`).
* **Health States:**
  * `UP / HEALTHY`: Database reachable and outbox backlog < 200 events.
  * `UP / DEGRADED`: Database reachable, but outbox backlog > 200 events (signals downstream consumer delay without rejecting inbound user traffic).
  * `DOWN`: Database unreachable.

---

## 3. Health Endpoint Security & Authorization Policy

Per `SecurityConfig.java`:
1. **Public Probes:**
   * `/actuator/health/liveness`: Publicly accessible (required by container orchestrator health checks).
   * `/actuator/health/readiness`: Publicly accessible for ingress load balancer readiness gating.
2. **Detailed Health Inspection:**
   * `/actuator/health`: Configured with `show-details: when_authorized` and `roles: "ADMIN,SUPER_ADMIN"`.
   * Unauthenticated or candidate users receive only `{ "status": "UP" }`.
   * Administrators with `ADMIN` or `SUPER_ADMIN` role receive detailed subsystem breakdowns.
3. **Data Protection Invariant:**
   * No JDBC connection strings containing passwords or usernames are ever returned in health check failure details.
   * Internal exceptions are scrubbed of credentials and candidate PII.

---

## 4. Verification Test Evidence

Verified by automated tests in `RecruitmentObservabilityAndOperationalReadinessTest.java`:
- `test01_healthLivenessProbe_neverFailsOnDependencyOutage`: Confirms liveness remains UP despite simulated dependency failures.
- `test02_healthReadinessProbe_evaluatesDatabaseConnectivity`: Confirms database failure switches readiness to DOWN without credential exposure.
- `test03_recruitmentSubsystemHealth_detectsStorageAndOutboxDegradation`: Confirms outbox backlog > 200 flags subsystem as DEGRADED while keeping overall status operational.
- `test04_healthEndpoints_neverExposeSecretsOrSensitiveDetails`: Confirms simulated exception messages containing passwords are completely sanitized.

