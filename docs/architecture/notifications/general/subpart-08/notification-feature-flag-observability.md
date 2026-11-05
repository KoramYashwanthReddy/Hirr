# Feature Flag Observability & Telemetry

## 1. Metrics & Counter Instrumentation

Feature flag evaluations and state mutations are instrumented via Micrometer and exposed through Spring Boot Actuator endpoints for Prometheus scraping.

### Canonical Metrics

1. **`hyrrapp_feature_flag_evaluations_total`** (Counter)
   - Dimensions: `flag_key`, `result` (`enabled` | `disabled`), `reason` (`GLOBAL_DEFAULT`, `TENANT_OVERRIDE`, `PERCENTAGE_ROLLOUT`, `EMERGENCY_KILL_SWITCH_ACTIVE`, `INACTIVE_STATUS`, `FLAG_EXPIRED`, etc.).
   - Used to monitor evaluation rates, canary cohort expansion, and unexpected spikes in flag-disabled requests.

2. **`hyrrapp_feature_flag_emergency_events_total`** (Counter)
   - Dimensions: `flag_key`, `action` (`disabled` | `restored`).
   - SRE alert trigger: any increase triggers P1/P2 incident notification in Slack/PagerDuty.

3. **`hyrrapp_feature_flag_cache_hits_total` / `hyrrapp_feature_flag_cache_misses_total`** (Counter)
   - Cache hit ratio monitoring (target: > 99.9% in steady-state).

---

## 2. Distributed Tracing & Logging Correlation

- Flag evaluations inherit active OpenTelemetry tracing context (`traceId`, `spanId`, `tenantId`, `correlationId`).
- Detailed log events:
  - `WARN`: Any invocation of emergency kill switch or attempt to access non-existent flag in production.
  - `INFO`: Flag lifecycle changes, tenant override adjustments, cache reload triggers.
  - `DEBUG`: Individual tenant cohort hash calculations and bucket decisions.

---

## 3. Recommended Prometheus Alerting Rules

```yaml
groups:
  - name: feature-flags-alerting
    rules:
      - alert: NotificationChannelEmergencyDisabled
        expr: increase(hyrrapp_feature_flag_emergency_events_total{action="disabled"}[1m]) > 0
        for: 0m
        labels:
          severity: critical
          tier: notifications
        annotations:
          summary: "Notification Channel Emergency Kill Switch Activated for {{ $labels.flag_key }}"
          description: "An operational kill switch was activated, suppressing notification deliveries for {{ $labels.flag_key }}."
```

