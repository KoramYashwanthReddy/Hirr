# HirrApp Actionable Alerting Policy & Taxonomy

## 1. Objectives & Alert Philosophy

HirrApp enforces an **actionable alerting policy** rooted in modern SRE best practices. Every alert must meet three criteria:
1. **Symptom-Oriented**: Focuses on user-impacting degradation rather than component-level noise.
2. **Actionable**: Directly references an operational runbook with immediate triage and remediation steps.
3. **Appropriately Prioritized**: Categorized under a strict 4-tier severity taxonomy to prevent alert fatigue.

---

## 2. Severity Taxonomy & Escalation Routing

| Severity | Definition & Impact | Paging Expectation | Target Initial Response | Escalation Path |
|---|---|---|---|---|
| **SEV-1 (Critical)** | Catastrophic outage; critical user journey blocked (Fast SLO burn, DB connection pool saturated, payment verification failure surge). | 24/7 Immediate On-Call Page (PagerDuty / Opsgenie) | **< 5 minutes** | Incident Commander -> Tech Lead -> Principal Architect |
| **SEV-2 (Major)** | Significant capability degradation without full outage (Slow SLO burn, P95 latency > 500ms, outbox backlog high, Kafka consumer lag). | Daytime Urgent Page / Slack `#alerts-critical` | **< 15 minutes** | Primary On-Call Engineer -> Secondary On-Call -> SRE Lead |
| **SEV-3 (Moderate)** | Localized issue or resilient degradation (Redis fallback active, refund failure elevated, single worker retry spike). | Automated ticket / Slack `#alerts-warning` | **< 4 hours (Business hours)** | Owning Feature Team Engineer |
| **SEV-4 (Informational)**| Routine diagnostic telemetry, maintenance event, deployment notification. | Asynchronous channel / daily audit summary | **Next Business Day** | Automated digest |

---

## 3. Production Alert Rule Catalog

### 3.1 Availability & SLO Alerts
* **HirrAppSloBudgetFastBurn** (`SEV-1`):
  - *Condition*: Error budget burning at > 14.4x rate (2% consumed in 1h).
  - *Runbook*: `docs/observability/incident-response-runbook.md#runbook-1-elevated-api-error-rate--slo-burn`
* **HirrAppSloBudgetSlowBurn** (`SEV-2`):
  - *Condition*: Error budget burning at > 6.0x rate (5% consumed in 6h).
  - *Runbook*: `docs/observability/incident-response-runbook.md#runbook-1-elevated-api-error-rate--slo-burn`

### 3.2 Infrastructure & Database Alerts
* **HirrAppDatabasePoolSaturation** (`SEV-1`):
  - *Condition*: `hyrrapp_db_pool_utilization_percent > 85%` for 2 minutes.
  - *Runbook*: `docs/observability/incident-response-runbook.md#runbook-2-database-connectivity--connection-pool-saturation`
* **HirrAppJvmHeapExhaustionRisk** (`SEV-1`):
  - *Condition*: `hyrrapp_jvm_heap_used_percent > 90%` for 5 minutes.
  - *Runbook*: `docs/observability/incident-response-runbook.md#runbook-6-jvm-heap-memory-exhaustion`

### 3.3 Latency & Performance Alerts
* **HirrAppP95LatencyDegraded** (`SEV-2`):
  - *Condition*: P95 HTTP request duration > 500ms for 5 minutes.
  - *Runbook*: `docs/observability/incident-response-runbook.md#runbook-3-high-request-latency--downstream-bottlenecks`

### 3.4 Dependency & Resilience Alerts
* **BillingRedisFallbackDegraded** (`SEV-3`):
  - *Condition*: `hirr_billing_redis_fallback_active == 1` for 3 minutes.
  - *Runbook*: `docs/observability/incident-response-runbook.md#runbook-4-redis-connectivity-failure--cache-fallback`
* **HirrAppKafkaConsumerFailureSpike** (`SEV-1`):
  - *Condition*: Consumer error rate > 0.2/sec for 3 minutes.
  - *Runbook*: `docs/observability/incident-response-runbook.md#runbook-5-kafka-consumer-lag--event-processing-failures`

---

## 4. Alert Flapping & Noise Suppression Controls

1. **Evaluation Windows (`for: Xm`)**:
   Alerts require sustained failure for configured evaluation periods (e.g. 2 to 5 minutes) before firing, preventing transient network blips from paging on-call engineers.
2. **Safe Test Environment Isolation**:
   Automated test suites use [AlertEvaluationEngine](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/alert/AlertEvaluationEngine.java) with mock in-memory event channels. **Zero external SMS, emails, or phone calls are dispatched during CI/CD test runs.**
