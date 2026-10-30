# HirrApp Module 43: Operational Dashboard Specification

## 1. Overview & Platform Architecture

This specification outlines the telemetry panels, metrics queries, visualization types, and operational views for the HirrApp Recruitment platform. 

The dashboard layout is designed for Prometheus / Grafana or Datadog visualization engines, fed by Spring Boot Actuator Micrometer metric endpoints (`/actuator/prometheus`).

---

## 2. Dashboard Panels & Query Specifications

### View A: Application & HTTP Overview
| Panel Title | Visualization Type | Query / Metric Expression | Description & Thresholds |
|---|---|---|---|
| **Request Throughput (RPS)** | Time-series Graph | `sum(rate(hyrrapp_http_requests_total[1m])) by (method)` | Total inbound HTTP requests per second partitioned by method. |
| **HTTP Error Rate (%)** | Single Stat + Trendline | `(sum(rate(hyrrapp_http_errors_total[1m])) / sum(rate(hyrrapp_http_requests_total[1m]))) * 100` | Percentage of requests failing with 4xx/5xx. Red threshold: > 2.0%. |
| **P95 Latency Distribution** | Time-series Graph | `histogram_quantile(0.95, sum(rate(hyrrapp_http_requests_duration_seconds_bucket[5m])) by (le))` | 95th percentile latency across all HTTP endpoints. Warning: > 250ms, Critical: > 500ms. |
| **JVM Process Memory & GC** | Multi-line Graph | `jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"} * 100` | Heap utilization percentage. Red threshold: > 85%. |

### View B: Database & Connection Pool
| Panel Title | Visualization Type | Query / Metric Expression | Description & Thresholds |
|---|---|---|---|
| **HikariCP Pool Utilization** | Gauge | `hikaricp_connections_active / hikaricp_connections_max * 100` | Current connection saturation percentage. Warning: > 70%, Critical: > 85%. |
| **Pending Borrowers** | Single Stat | `hikaricp_connections_pending` | Number of threads stalled waiting for an available DB connection. Alert if > 0 for > 30s. |
| **Database Response Latency** | Time-series Graph | `hikaricp_connections_acquire_seconds` | Time taken to borrow a connection from the pool. Warning: > 50ms. |
| **Redis Connection State** | Status Indicator | `hyrrapp_redis_connection_state` | 1 = Healthy Redis connection, 0 = Operating on local in-memory fallback. |

### View C: Recruitment Workflow Telemetry
| Panel Title | Visualization Type | Query / Metric Expression | Description & Thresholds |
|---|---|---|---|
| **Application Submissions Rate** | Stacked Bar Chart | `sum(rate(hyrrapp_recruitment_application_submissions_total[5m])) by (outcome)` | Submissions per minute split by `success`, `duplicate`, and `validation_failed`. |
| **State Machine Transitions** | Stacked Area Chart | `sum(rate(hyrrapp_recruitment_workflows_total{operation="stage_transition"}[5m])) by (stage)` | Movement of candidates across stages (`APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER`, `HIRED`). |
| **Stage Transition Conflicts** | Time-series Graph | `sum(rate(hyrrapp_recruitment_transitions_conflicts_total[1m])) by (conflict_type)` | Optimistic lock failures and illegal transitions per minute. Alert if > 5/min. |
| **Interview Conflicts & Bookings** | Time-series Graph | `sum(rate(hyrrapp_recruitment_interview_conflicts_total[5m]))` | Scheduling double-booking attempts. Alert if > 0. |
| **Offer Processing Health** | Status Matrix | `sum(increase(hyrrapp_recruitment_offers_total[1h])) by (operation, outcome)` | Hourly volume of offers drafted, approved, and accepted vs failures. |

### View D: Background Jobs & Transactional Outbox
| Panel Title | Visualization Type | Query / Metric Expression | Description & Thresholds |
|---|---|---|---|
| **Outbox Pending Backlog** | Gauge + Graph | `hyrrapp_recruitment_outbox_backlog` | Number of unpublished domain events in the outbox queue. Warning: > 50, Critical: > 200. |
| **Outbox Dispatch Rate** | Time-series Graph | `sum(rate(hyrrapp_outbox_dispatched_total[1m])) by (event_type)` | Events published to message broker per second. |
| **Outbox Retries & Dead Letters** | Time-series Graph | `sum(rate(hyrrapp_outbox_retries_total[5m]))` + `hyrrapp_outbox_quarantine_total` | Failed event dispatches and poisoned events relegated to dead-letter storage. |
| **Notification Dispatch Success** | Pie Chart | `sum(increase(hyrrapp_recruitment_notifications_total[1h])) by (outcome)` | Ratio of candidate emails successfully delivered vs provider drops. |

### View E: Security, Audit & Tenant Isolation
| Panel Title | Visualization Type | Query / Metric Expression | Description & Thresholds |
|---|---|---|---|
| **Authentication Failures** | Time-series Graph | `sum(rate(hyrrapp_http_requests_total{status_class="4xx",uri="/api/auth/login"}[1m]))` | Spike detection for credential brute-forcing or dictionary attacks. |
| **Authorization Denials (403)** | Time-series Graph | `sum(rate(hyrrapp_http_requests_total{status_class="403"}[1m]))` | Unauthorized cross-tenant or role violation attempts. |
| **Sensitive Data Redaction Events** | Counter | `sum(rate(hyrrapp_sensitive_data_redactions_total[5m]))` | Frequency of PII or credential stripping in operational logs. |

---

## 3. Deployment Status

- Local testing and staging environments utilize the embedded Simple / In-Memory Micrometer registry and `/actuator/metrics` endpoints.
- Prometheus configuration scraper targets: `http://localhost:8080/actuator/prometheus`.
- Grafana dashboard JSON template is provisioned for enterprise production rollout.

