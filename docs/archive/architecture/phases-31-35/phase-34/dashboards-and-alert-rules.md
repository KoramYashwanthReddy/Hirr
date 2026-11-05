# HirrApp Module 34 — Dashboards and Alert Rules Specification

## 1. Overview

HirrApp defines standardized alert rules and dashboard layouts matching industry Google SRE multi-window, multi-burn-rate alerting practices. Alerts are classified by urgency and bound directly to actionable runbook URLs.

---

## 2. Standard Alert Rules Catalog

| Rule Identifier | Severity | Category | SLI / Metric Target | Operator & Threshold | Eval Window | Summary |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `HirrAppSloBudgetFastBurn` | `SEV_1_CRITICAL` | Availability | `hyrrapp_slo_error_budget_burn_rate` | `> 14.4` | 2 min | Fast error budget burn (burning >2% of 30-day budget in 1 hour). |
| `HirrAppDatabasePoolSaturation` | `SEV_1_CRITICAL` | Infrastructure | `hyrrapp_db_pool_utilization_percent` | `> 85.0%` | 2 min | HikariCP pool utilization > 85%. Connection starvation imminent. |
| `HirrAppP95LatencyDegraded` | `SEV_2_MAJOR` | Latency | `hyrrapp_http_p95_latency_ms` | `> 500.0 ms` | 5 min | P95 latency exceeds 500ms for more than 5 minutes. |
| `BillingRedisFallbackDegraded` | `SEV_3_MODERATE` | Dependency | `hirr_billing_redis_fallback_active` | `> 0.0` | 3 min | Redis unavailable; local bounded in-memory rate limiter active. |
| `OutboxPipelineLagElevated` | `SEV_2_MAJOR` | Messaging | `hyrrapp_outbox_events_lag` | `> 1000` | 10 min | Unpublished outbox events accumulating; delivery worker lag. |

---

## 3. Severity Classification Matrix

- **SEV-1 (Critical)**: Immediate customer-facing outage or data hazard. PagerDuty on-call alert triggered 24/7. Response target: < 15 minutes.
- **SEV-2 (Major)**: Partial degradation or imminent saturation (e.g. P95 latency > 500ms, elevated outbox lag). Alert to on-call engineer during working hours. Response target: < 1 hour.
- **SEV-3 (Moderate)**: Non-critical subsystem fallback engaged (e.g. in-memory cache fallback active, single node degradation). Ticket created for next-business-day triage.
- **SEV-4 (Low / Informational)**: Anomaly detected with zero customer impact. Logged for trend analysis.

---

## 4. Super Admin Observability Dashboard Components

The administrative frontend (`frontend/app/superadmin/observability/`) provides 4 primary views:
1. **Live Distributed Traces Explorer**: Real-time table of captured spans with sub-millisecond durations, status badges (OK vs ERROR), and search filters for trace IDs and span names.
2. **Alert Management & Evaluation Simulator**: Active firing alerts with severity indicators and runbook links, plus interactive metric evaluation for testing and drill validation.
3. **Sensitive Data Redaction Sandbox**: Diagnostic utility to test and demonstrate regex masking against mock payloads containing credentials, credit cards, or OTPs.
4. **SLO & Prometheus Pipeline Monitor**: Live metrics breakdown showing total requests, error rates, P95 latency, Hikari pool utilization, JVM memory, and scrape status.

