# Module 107: Service Health Monitoring, Metrics, Alerting & Operational Dashboards
## Phase 22 — Reliability, Observability & Performance
### Implementation Map & Architectural Invariant Verification

---

### 1. Executive Context & Modular Architecture

HirrApp Module 107 builds the unified **Service Health Monitoring, Telemetry Aggregation, Alert Lifecycle & Operational Dashboard** foundation of Phase 22, directly integrating with the correlation and tracing capabilities delivered in Module 106.

The architecture connects:
1. **Service Health Probes**: Bounded-timeout probes inspecting application liveness, database readiness, cache subsystems, and background outbox queues.
2. **Metrics Telemetry**: Normalization of Micrometer runtime indicators (HTTP requests, error rates, P95 latencies, JVM heap, HikariCP pool utilization, outbox lag).
3. **Alert Evaluation Engine**: Persistent rule evaluation with fingerprint deduplication, consecutive failure thresholds, and automatic recovery detection.
4. **Alert Lifecycle Machine**: Transition engine enforcing `FIRING` $\to$ `ACKNOWLEDGED` $\to$ `RESOLVED` / `SUPPRESSED` states with full audit logging.
5. **Notification Integration**: Idempotent dispatching into HirrApp's `NotificationService`.
6. **SRE Operational Workspace**: Responsive 4-tab operational console providing real-time visibility into microservice health, alert triage, and telemetry configuration.

---

### 2. Core Invariants & Technical Controls

| Invariant ID | Name | Architectural Control | Enforcement Mechanism |
|---|---|---|---|
| **INV-MON-01** | Decoupled Liveness & Readiness | Liveness checks solely JVM viability; DB downtime affects Readiness only | `HyrrAppLivenessProbeIndicator`, `SupportServiceHealthMonitoringService` |
| **INV-MON-02** | Bounded Probe Timeout | Probes enforce strict 2-second connection/validation timeouts | `DataSource.getConnection().isValid(2)`, bounded futures |
| **INV-MON-03** | Alert Fingerprint Deduplication | Fingerprint `sha256(ruleId:serviceId:metric:env)` prevents duplicate alert storms | `SupportAlertManagementServiceImpl.computeFingerprint` |
| **INV-MON-04** | Validated State Transitions | `FIRING` $\to$ `ACKNOWLEDGED` $\to$ `RESOLVED` or `SUPPRESSED` | `SupportAlertManagementServiceImpl.acknowledgeAlert`, `resolveAlert` |
| **INV-MON-05** | Automated Recovery Verification | Metrics dropping below threshold trigger auto-resolution | `SupportAlertManagementServiceImpl.evaluateRule` |
| **INV-MON-06** | Low Cardinality Metrics | Strictly prohibits PII, emails, user IDs, or raw URLs in metric tags | `UriTemplateNormalizer`, `HttpRequestObservabilityMetrics` |
| **INV-MON-07** | Auditor Zero-Mutation Guard | Auditors are strictly read-only; prohibited from mutating alerts or rules | `SupportSecurityEvaluator.canManageAlerts`, `canManageAlertRules` |
| **INV-MON-08** | Idempotent Notification Dispatch | Stable idempotency key prevents duplicate notification delivery | `CreateNotificationCommand.idempotencyKey` |

---

### 3. Alert Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> FIRING: Metric Breached / Probe Failed
    FIRING --> FIRING: Repeated Evaluation (Increment occurrenceCount)
    FIRING --> ACKNOWLEDGED: Operator Triage & Investigation Note
    FIRING --> RESOLVED: Metric Recovers or Admin Manual Resolution
    FIRING --> SUPPRESSED: Maintenance Window or Snooze
    ACKNOWLEDGED --> RESOLVED: Condition Recovers or Verified Resolution
    ACKNOWLEDGED --> SUPPRESSED: Temporary Suppression
    SUPPRESSED --> FIRING: Suppression Window Expires & Still Breached
    RESOLVED --> [*]
```

---

### 4. Database Schema Specification (Migration V295_21)

1. `support_monitored_services`:
   - Service metadata, environment, deployment version, health status (`HEALTHY`, `DEGRADED`, `UNHEALTHY`, `UNKNOWN`, `MAINTENANCE`), readiness status, liveness status, consecutive failures, and timestamps.
2. `support_alert_rules`:
   - Configurable rules with service target, metric name, comparison operator, threshold, evaluation window, consecutive failure requirement, severity, and enabled flag.
3. `support_alert_occurrences`:
   - Persistent alert incidents with unique fingerprint, status (`FIRING`, `ACKNOWLEDGED`, `RESOLVED`, `SUPPRESSED`), occurrence count, first/last triggered timestamps, acknowledgement details, and resolution details.
4. `support_alert_lifecycle_events`:
   - Immutable audit trail recording every state change, actor, timestamp, and optional investigation note.

