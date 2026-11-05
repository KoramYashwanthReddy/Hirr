# Monitoring and Incident Management Runbook

## 1. Observability Topology
HUSP telemetry is exposed via Spring Boot Actuator and Prometheus:
* **Metrics Endpoint**: `GET /actuator/prometheus`
* **Health Endpoint**: `GET /actuator/health`
* **Liveness & Readiness**: `GET /actuator/health/liveness`, `GET /actuator/health/readiness`
* **Log Aggregation**: Structured JSON logs emitted to `STDOUT` with MDC context (`traceId`, `spanId`, `tenantId`).

## 2. Key Operational Metrics & Alerting Rules
| Metric Identifier | Description | Warning Threshold | Critical Threshold | Action |
| :--- | :--- | :--- | :--- | :--- |
| `husp.search.requests.latency` | P95 search API latency | > 150ms | > 250ms | Check OpenSearch node CPU and scale search pods. |
| `husp.search.requests.errors` | 5xx error rate | > 0.5% | > 2.0% | Investigate application stack traces and DB connectivity. |
| `husp.search.cache.hit_ratio` | L1 + L2 cache hit percentage | < 60% | < 40% | Verify Redis availability and TTL configurations. |
| `kafka.consumer.lag` | CDC ingestion consumer lag | > 5,000 | > 20,000 | Inspect `hyrrapp.search.cdc.dlt` for poison-pill events. |
| `hikaricp.connections.active` | Active database connections | > 8 | = 10 (Saturation) | Check long-running queries or database lock contention. |

## 3. Incident Severity Tiers & Escalation Matrix
* **SEV-1 (Critical Outage)**:
  * *Condition*: Unified search completely unreachable or returning 100% 500 errors.
  * *Escalation*: SRE Lead + Search Architect immediately alerted (PagerDuty); 15-minute response SLA.
  * *Recovery*: Check OpenSearch and DB health; activate circuit breaker fallback if OpenSearch down.
* **SEV-2 (High Degradation)**:
  * *Condition*: P95 latency > 300ms, or candidate search domain failing while job search works.
  * *Escalation*: Primary on-call engineer alerted; 30-minute response SLA.
* **SEV-3 (Medium Anomaly)**:
  * *Condition*: Elevated cache misses or transient CDC consumer lag.
  * *Escalation*: Investigation within standard business hours; 4-hour response SLA.
* **SEV-4 (Minor)**:
  * *Condition*: Minor UI highlighting defect or missing synonym mapping.
  * *Escalation*: Tracked in standard engineering sprint backlog.

## 4. Runbook Verdict
* **Status**: **PASS**

