# MODULE 06 — OPERATIONAL READINESS & DEPLOYMENT RUNBOOK

## 1. Container & Deployment Topology

HirrApp supports two production-aligned deployment models:
1. **Containerized Multi-Service Deployment (Docker Compose)**: Ideal for staging, testing, and isolated on-premise environments.
2. **Kubernetes Cluster Orchestration**: Production deployment utilizing native Pod DNS, ConfigMaps, and Kubernetes Secrets.

```
       [ Public Ingress / TLS Load Balancer ]
                         │
                         ▼
             [ hyrrapp-gateway :8081 ]
                         │
       ┌─────────────────┼─────────────────┐
       ▼                 ▼                 ▼
[ monolith :8080 ] [ billing :8083 ] [ notification :8082 ]
       │                 │                 │
       ▼                 ▼                 ▼
 [ postgres:5432 ] [ billing_db ]    [ notification_db ]
       │
       ▼
 [ redis:6379 ] (Optional Cache)
```

---

## 2. Docker Compose Deployment Definition

```yaml
version: '3.8'

services:
  hyrrapp-gateway:
    image: hyrrapp/gateway:latest
    container_name: hirrapp-gateway
    ports:
      - "8081:8081"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - HYRRAPP_SERVICES_INTERNAL_SERVICE_KEY=${INTERNAL_SERVICE_KEY}
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8081/actuator/health/readiness"]
      interval: 10s
      timeout: 3s
      retries: 3
    depends_on:
      - hyrrapp-monolith
      - hyrrapp-billing
      - hyrrapp-notification

  hyrrapp-monolith:
    image: hyrrapp/monolith:latest
    container_name: hirrapp-monolith
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/hyrrapp
      - SPRING_DATASOURCE_USERNAME=hyrrapp_user
      - SPRING_DATASOURCE_PASSWORD=${DB_PASSWORD}
      - HYRRAPP_SERVICES_INTERNAL_SERVICE_KEY=${INTERNAL_SERVICE_KEY}
      - SERVER_SHUTDOWN=graceful
      - SPRING_LIFECYCLE_TIMEOUT_PER_SHUTDOWN_PHASE=30s
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health/readiness"]
      interval: 10s
      timeout: 3s
      retries: 3

  hyrrapp-billing:
    image: hyrrapp/billing-service:latest
    container_name: hirrapp-billing
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - HYRRAPP_SERVICES_INTERNAL_SERVICE_KEY=${INTERNAL_SERVICE_KEY}
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health/readiness"]
      interval: 10s
      timeout: 3s
      retries: 3

  hyrrapp-notification:
    image: hyrrapp/notification-service:latest
    container_name: hirrapp-notification
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - HYRRAPP_SERVICES_INTERNAL_SERVICE_KEY=${INTERNAL_SERVICE_KEY}
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health/readiness"]
      interval: 10s
      timeout: 3s
      retries: 3
```

---

## 3. Operational Invariants & Safeguards

### 3.1. Secret Injection & Zero Leakage
* All secrets (`INTERNAL_SERVICE_KEY`, `DB_PASSWORD`, `JWT_SECRET`) are provided via environment variables.
* Startup logs mask secrets via `SensitiveDataRedactor` and `ConfigurationSafetyValidator`.

### 3.2. Cascading Failure Immunity
* Downstream service crashes or maintenance windows do NOT cause caller container restarts because liveness probes (`/actuator/health/liveness`) remain green.
* Retries are bounded to 3 attempts with exponential backoff and jitter, preventing retry storms.
* Circuit breakers fast-fail traffic after 5 consecutive failures, preserving caller CPU and memory.
* Bulkheads bound concurrency to 25 calls per downstream service, isolating downstream saturation.

### 3.3. Graceful Draining
* On `SIGTERM`, Spring Boot initiates a 30-second graceful shutdown.
* Readiness probe transitions to `OUT_OF_SERVICE`, allowing the load balancer to drain connections before JVM termination.

---

## 4. Production Observability & Alerting Playbook

| Metric Alert | Trigger Condition | Severity | Actionable Triage Step |
|---|---|---|---|
| **CircuitBreakerTripped** | `rate(internal_communication_circuit_breaker_tripped[2m]) > 0` | **P2 High** | Inspect downstream service logs for 5xx errors, OOM, or database saturation. |
| **BulkheadSaturation** | `rate(internal_communication_bulkhead_rejections[2m]) > 5` | **P2 High** | Downstream concurrency limit reached. Scale downstream service replicas or check for slow database transactions. |
| **ResolutionFailures** | `rate(internal_communication_resolution_failures[1m]) > 0` | **P1 Critical (Security)** | Potential SSRF attempt or malformed internal service discovery identifier. Check gateway ingress logs. |
| **HighRetryRate** | `rate(internal_communication_retries[5m]) > 20` | **P3 Medium** | Intermittent network packet loss or transient database locks between microservices. |
