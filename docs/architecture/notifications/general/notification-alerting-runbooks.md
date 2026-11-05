# Module 34: Notification Alerting Rules & Operational Incident Runbooks

## 1. Actionable Alert Catalog

The `AlertEvaluationEngine` monitors real-time telemetry signals against defined Service Level Objectives (SLOs) and infrastructure boundaries:

| Alert Rule Name | Category | Severity | Threshold Expression | Evaluation Window | Operational Impact |
|---|---|---|---|---|---|
| `HirrAppSloBudgetFastBurn` | `AVAILABILITY` | `SEV_1_CRITICAL` | `hyrrapp_slo_error_budget_burn_rate > 14.4` | 120s | Rapid exhaustion (>2% in 1 hour) of monthly availability budget. Critical user notifications failing. |
| `HirrAppDatabasePoolSaturation` | `INFRASTRUCTURE`| `SEV_1_CRITICAL` | `hyrrapp_db_pool_utilization_percent > 85.0` | 120s | HikariCP pool exhaustion; threads queuing; DB timeouts imminent. |
| `HirrAppP95LatencyDegraded` | `PERFORMANCE` | `SEV_2_MAJOR` | `hyrrapp_http_p95_latency_ms > 500.0` | 300s | API response times degraded; candidate & recruiter experience impacted. |
| `BillingRedisFallbackDegraded` | `RESILIENCE` | `SEV_3_MODERATE` | `billing_redis_fallback_events > 0` | 60s | Redis cache unreachable; service running on in-memory / direct DB fallback. |
| `NotificationDeliveryFailureSpike`| `DELIVERY` | `SEV_1_CRITICAL` | `hyrrapp_notification_failure_rate_percent > 15.0` | 180s | Elevated email or webhook delivery errors; provider throttling or DNS issue. |

---

## 2. Operational Incident Runbooks

### Runbook 1: Elevated Notification Failure Rate (`NotificationDeliveryFailureSpike`)
- **Severity**: SEV-1 Critical
- **Symptoms**: `hyrrapp.notifications.processed.total{outcome="FAILED"}` increasing; alert `NotificationDeliveryFailureSpike` firing.
- **Triage Steps**:
  1. Inspect `/api/admin/observability/metrics` for breakdown of `hyrrapp.email.delivery.failures.total` by `error_type` and `provider`.
  2. Inspect `/api/admin/observability/traces` for recent failed spans matching `DISPATCH notification.email`.
  3. Verify provider connectivity: check if third-party email API (e.g. SendGrid, Mailgun, AWS SES) is reporting an outage or rate limit (HTTP 429).
- **Mitigation**:
  1. If primary provider is degraded, activate provider failover via `NotificationEmailProperties.setProviderId("backup-provider")`.
  2. For rate-limiting (429), enable queue deferral / exponential backoff on `BackgroundJobSchedulerService`.

---

### Runbook 2: Database Connection Pool Saturation (`HirrAppDatabasePoolSaturation`)
- **Severity**: SEV-1 Critical
- **Symptoms**: Hikari pool active connections $\ge 85\%$; connection acquisition timeout logs appearing.
- **Triage Steps**:
  1. Check PostgreSQL active queries:
     ```sql
     SELECT pid, now() - pg_stat_activity.query_start AS duration, query, state
     FROM pg_stat_activity
     WHERE state != 'idle' AND datname = 'hyrrapp'
     ORDER BY duration DESC;
     ```
  2. Identify long-running transactions or lock contentions in `notification_automation_executions` or `notification_outbox`.
- **Mitigation**:
  1. Terminate blocked long-running queries (`SELECT pg_terminate_backend(pid);`).
  2. If traffic surged legitimately, adjust HikariCP maximum pool size via environment variable `HIRR_NOTIFICATION_HIKARI_MAX_POOL_SIZE`.

---

### Runbook 3: P95 Latency Degradation (`HirrAppP95LatencyDegraded`)
- **Severity**: SEV-2 Major
- **Symptoms**: End-to-end API latency exceeds 500ms for over 5 minutes.
- **Triage Steps**:
  1. Query `/api/admin/observability/traces` to identify the slowest spans.
  2. Check if slowdown is concentrated in database reads, external REST calls, or template variable rendering.
- **Mitigation**:
  1. Check database indexes on `notifications` (`user_id`, `created_at`, `status`).
  2. Ensure external identity and billing validation calls utilize cached tokens and bulkheads.

