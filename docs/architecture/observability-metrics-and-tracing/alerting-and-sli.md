# PHASE F — ALERTING & SERVICE-LEVEL INDICATORS (SLIs)

## 1. Service Level Indicators (SLIs) & Objectives (SLOs)

HirrApp defines measurable, objective indicators based on the Google SRE Four Golden Signals (Latency, Traffic, Errors, Saturation).

| SLI Name | Indicator Formula | Target SLO | Evaluation Window | Criticality |
|---|---|---|---|---|
| **Availability (HTTP)** | `100 * (1 - (rate(hyrrapp_http_requests_total{status_class="5xx"}[5m]) / rate(hyrrapp_http_requests_total[5m])))` | **>= 99.9%** | Rolling 30 Days | P1 — High |
| **P95 Latency (Core APIs)** | `histogram_quantile(0.95, rate(hyrrapp_http_requests_duration_seconds_bucket{uri=~"/api/.*"}[5m]))` | **< 250ms** | 5 Minutes | P2 — Medium |
| **Internal REST Success Rate** | `100 * (rate(hyrrapp_internal_requests_total{outcome="SUCCESS"}[5m]) / rate(hyrrapp_internal_requests_total[5m]))` | **>= 99.95%** | 5 Minutes | P1 — High |
| **Outbox Backlog Accumulation** | `hyrrapp_outbox_backlog` | **< 100 events** | Continuous Gauge | P1 — High |
| **Outbox Oldest Event Delay** | `hyrrapp_outbox_oldest_event_age_seconds` | **< 60 seconds** | Continuous Gauge | P1 — High |
| **Database Pool Saturation** | `hikaricp_connections_pending / (hikaricp_connections_active + hikaricp_connections_idle)` | **< 0.8 (80%)** | 1 Minute | P1 — High |

---

## 2. Production Prometheus Alert Rules

Below is the validated Prometheus alert configuration (`prometheus-alerts.yaml`) ready for integration into Alertmanager or Prometheus Operator:

```yaml
groups:
  - name: hirrapp-observability-alerts
    rules:
      # 1. High HTTP Error Rate Alert
      - alert: HighHttpErrorRate
        expr: >
          (sum(rate(hyrrapp_http_requests_total{status_class="5xx"}[5m]))
          / sum(rate(hyrrapp_http_requests_total[5m]))) > 0.01
        for: 2m
        labels:
          severity: critical
          team: platform-core
        annotations:
          summary: "HTTP 5xx error rate exceeded 1% for 2 minutes on {{ $labels.instance }}"
          description: "Current error rate is {{ $value | humanizePercentage }}. Check application logs with correlationId."

      # 2. Internal Communication Timeout Surge
      - alert: InternalRestTimeoutsSurge
        expr: sum(rate(hyrrapp_internal_requests_timeouts_total[5m])) by (caller, target_service) > 5
        for: 2m
        labels:
          severity: warning
          team: platform-core
        annotations:
          summary: "Internal HTTP calls from {{ $labels.caller }} to {{ $labels.target_service }} are timing out"
          description: "Over 5 timeouts/sec recorded between services. Check target service health and readiness."

      # 3. Transactional Outbox Lag / Stalled Dispatch
      - alert: OutboxLaggingCritical
        expr: hyrrapp_outbox_oldest_event_age_seconds > 180
        for: 3m
        labels:
          severity: critical
          team: platform-events
        annotations:
          summary: "Transactional outbox events stalled for > 180s on {{ $labels.service }}"
          description: "Oldest pending event age is {{ $value }}s. Dispatch worker or event broker may be unreachable."

      # 4. Outbox Dead-Letter Quarantine Spikes
      - alert: OutboxQuarantineSpike
        expr: sum(rate(hyrrapp_outbox_quarantine_total[10m])) by (event_type) > 0
        for: 1m
        labels:
          severity: critical
          team: platform-events
        annotations:
          summary: "Events are entering dead-letter quarantine: {{ $labels.event_type }}"
          description: "Events exceeded max retries. Investigate consumer errors or schema contract mismatches."

      # 5. Database Connection Pool Exhaustion
      - alert: HikariPoolExhaustion
        expr: hikaricp_connections_pending > 0
        for: 1m
        labels:
          severity: critical
          team: database-infra
        annotations:
          summary: "Threads waiting for database connections on pool {{ $labels.pool }}"
          description: "Database connection pool is saturated. Pending connection requests: {{ $value }}."

      # 6. Service Readiness Degradation
      - alert: ServiceReadinessDegraded
        expr: hyrrapp_readiness_state{status="DOWN"} == 1
        for: 1m
        labels:
          severity: warning
          team: platform-core
        annotations:
          summary: "Service {{ $labels.service }} failed readiness probe"
          description: "Instance is not accepting traffic. Check database connectivity details."
```

---

## 3. Operational Response Playbook

| Alert | Immediate Triage Step | Log Filter / Command |
|---|---|---|
| `HighHttpErrorRate` | Check top failing route templates and error logs | `grep "ERROR" /var/log/hyrrapp/*.log \| grep "HTTP"` |
| `InternalRestTimeoutsSurge` | Inspect target service latency and network connectivity | Filter logs for `InternalServiceRequestInterceptor` timeout warnings |
| `OutboxLaggingCritical` | Check transactional outbox poller thread and DB locks | Query `outbox_events` table for `status = 'PENDING'` and `retry_count` |
| `OutboxQuarantineSpike` | Inspect quarantine reason in dead-letter entries | Query `outbox_events` table for `status = 'QUARANTINE'` |
| `HikariPoolExhaustion` | Inspect slow queries and transaction durations | Query `pg_stat_activity` for active long-running transactions |
