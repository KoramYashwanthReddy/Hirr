# HirrApp Module 34 — Health, Readiness and Management Endpoints

## 1. Overview

HirrApp implements comprehensive health checking, Kubernetes liveness/readiness probes, and secure management endpoints via Spring Boot Actuator and dedicated Super Admin REST controllers.

---

## 2. Kubernetes Probes

```mermaid
flowchart LR
    Kubelet["Kubernetes Kubelet / Ingress"] -->|HTTP GET /actuator/health/liveness| Live["Liveness Probe (Is JVM alive?)"]
    Kubelet -->|HTTP GET /actuator/health/readiness| Ready["Readiness Probe (Can accept traffic?)"]
    Live -->|UP| PassL["Keep Container Running"]
    Live -->|DOWN| Restart["Restart Container"]
    Ready -->|UP: DB & Cache OK| PassR["Route User Traffic"]
    Ready -->|DOWN: DB Unreachable| Drain["Remove from Ingress Endpoints"]
```

### 2.1 Liveness Probe (`GET /actuator/health/liveness`)
- Verifies that the internal JVM process, thread scheduling, and event loops are non-blocking.
- Does not check downstream database connectivity (a database failure should not cause cascading container restarts).
- Implemented by `HyrrAppLivenessProbeIndicator` and Spring Boot `LivenessState`.
- Returns HTTP 200 `{"status": "UP"}`.

### 2.2 Readiness Probe (`GET /actuator/health/readiness`)
- Evaluates whether the container is ready to accept incoming customer requests.
- Validates database connection availability (`HikariCP`), Redis connectivity (or confirmed memory fallback), and schema validation.
- If the database is unreachable, returns HTTP 503 `{"status": "DOWN"}`. Kubernetes automatically removes the pod from the service load balancer until connectivity is restored.

---

## 3. Prometheus Metrics Endpoint (`GET /actuator/prometheus`)

Enabled via `micrometer-registry-prometheus`. Exposes all registered Micrometer counters, gauges, and timers in OpenMetrics exposition format for Prometheus scrapers:
```
# HELP hyrrapp_http_requests_total Total count of processed HTTP requests
# TYPE hyrrapp_http_requests_total counter
hyrrapp_http_requests_total{method="GET",outcome="SUCCESS",status_class="2xx",uri="/api/v1/jobs/{id}"} 1284.0
hyrrapp_http_requests_total{method="POST",outcome="SUCCESS",status_class="2xx",uri="/api/v1/applications"} 340.0
# HELP hyrrapp_db_pool_utilization_percent HikariCP database connection pool utilization
# TYPE hyrrapp_db_pool_utilization_percent gauge
hyrrapp_db_pool_utilization_percent{pool="HikariPool-1"} 25.0
```

---

## 4. Super Admin Observability REST API (`/api/v1/observability/*`)

Restricted to `ADMIN` and `SUPER_ADMIN` roles via Spring Security:

| Endpoint | Method | Response Description |
| :--- | :--- | :--- |
| `/api/v1/observability/health` | `GET` | Aggregated health status with database, cache, tracing, and alert breakdowns. |
| `/api/v1/observability/metrics/summary`| `GET` | High-level summary of request volumes, error rate, P95 latency, JVM heap, DB pool. |
| `/api/v1/observability/traces/recent` | `GET` | Recent finished trace spans with filtering by trace ID, span name, duration, and status. |
| `/api/v1/observability/alerts/active` | `GET` | List of currently FIRING alert events with severity, thresholds, and runbook links. |
| `/api/v1/observability/alerts/history`| `GET` | Historical alert state transitions (FIRING -> RESOLVED). |
| `/api/v1/observability/alerts/evaluate`| `POST`| Simulates or triggers alert rule evaluation against a metric value. |
| `/api/v1/observability/redaction/test` | `POST`| Diagnostic sandbox validating regex masking against test text. |

