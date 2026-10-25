# HirrApp Incident Response Runbooks & Operational Playbooks

## 1. The 15-Step Incident Lifecycle

```
[Phase A: Detection & Declaration]
  1. Detection (Prometheus Alert / Health Check / SRE Telemetry)
  2. Triage (Assess blast radius and user impact)
  3. Severity Classification (SEV-1 Critical, SEV-2 Major, SEV-3 Moderate)
  4. Incident Declaration (Create incident record INC-YYYYMMDD-XXXX)
  5. Incident Commander Assignment (Transfer control to designated lead)
         |
         v
[Phase B: Containment & Investigation]
  6. Impact Assessment (Identify impacted tenants, CUJs, endpoints)
  7. Containment (Enable rate limiting, circuit breaker, or maintenance mode)
  8. Investigation (Trace IDs, correlation IDs, structured JSON logs)
  9. Mitigation (Rollback deployment, expand pool, restart pods, failover)
         |
         v
[Phase C: Recovery & Validation]
  10. Service Recovery (Verify dependent state and database health)
  11. System Validation (Run smoke test suite; verify error budget burn halts)
  12. Stakeholder Communication (Post updates to status page & internal channels)
  13. Formal Resolution (Close incident; mark state RESOLVED)
         |
         v
[Phase D: Learning & Continuous Improvement]
  14. Blameless Post-Incident Review (Conduct blameless retrospective)
  15. Corrective Action Tracking (Assign action items with Jira/issue tickets)
```

---

## 2. Standardized Incident Roles

* **Incident Commander (IC)**: Owns overall response coordination, severity determination, mitigation approval, and stakeholder status updates.
* **Technical Lead (TL)**: Coordinates debugging, log analysis via correlation ID, code inspection, and hotfix generation.
* **Database / SRE Lead**: Owns connection pool tuning, database failover, and Redis/Kafka broker health.
* **Communications Lead**: Posts updates to internal teams and external status portals.
* **Scribe**: Logs real-time timeline actions and decisions within the incident record.

---

## 3. Actionable Operational Runbooks

### Runbook 1: Elevated API Error Rate & Fast SLO Burn (`SEV-1`)

* **Symptoms**: Alert `HirrAppSloBudgetFastBurn` firing; HTTP 5xx error rate burning > 2% error budget per hour.
* **Triage & Diagnosis**:
  1. Inspect correlated logs in Kibana / Grafana Loki:
     ```json
     level: "ERROR" AND service: "hyrrapp-backend"
     ```
  2. Filter top failing endpoints via Prometheus:
     ```promql
     topk(5, sum by (route) (rate(hyrrapp_http_errors_total[5m])))
     ```
* **Mitigation**:
  - If triggered by a recent release, execute zero-downtime rollback:
    ```bash
    kubectl rollout undo deployment/hirrapp-backend -n hirrapp
    ```
  - If caused by downstream partner timeout, trip circuit breaker to shed load.

---

### Runbook 2: Database Connectivity & Connection Pool Saturation (`SEV-1`)

* **Symptoms**: Alert `HirrAppDatabasePoolSaturation` firing; HikariCP pool utilization > 85%.
* **Triage & Diagnosis**:
  1. Check active database connections:
     ```promql
     hyrrapp_db_pool_active
     ```
  2. Inspect slow queries and locked transactions in database metrics.
* **Mitigation**:
  - Scale up backend application pods horizontally to distribute read queries, or temporarily increase `maximum-pool-size` in ConfigMap:
    ```yaml
    SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE: "30"
    ```
  - Terminate long-running unindexed reporting queries.

---

### Runbook 3: High Request Latency & Downstream Bottlenecks (`SEV-2`)

* **Symptoms**: Alert `HirrAppP95LatencyDegraded` firing; P95 response latency > 500ms.
* **Triage & Diagnosis**:
  1. Inspect OpenTelemetry traces in Jaeger / Grafana Tempo:
     Locate spans with duration > 500ms; determine whether latency originates from database I/O, external ATS webhooks, or password hashing.
  2. Review Redis cache hit ratios.
* **Mitigation**:
  - Warm Redis cache for popular job searches.
  - Temporarily bypass heavy AI candidate recommendation calculations during traffic surges.

---

### Runbook 4: Redis Connectivity Failure & Cache Fallback (`SEV-3`)

* **Symptoms**: Alert `BillingRedisFallbackDegraded` firing; `hirr_billing_redis_fallback_active == 1`.
* **Triage & Diagnosis**:
  1. Check Redis pod status:
     ```bash
     kubectl get pods -l app=redis -n hirrapp
     ```
  2. Inspect [RedisRateLimitService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/RedisRateLimitService.java) logs:
     Verify local in-memory fallback buckets are enforcing limits without memory exhaustion.
* **Mitigation**:
  - Restart Redis deployment:
    ```bash
    kubectl rollout restart deployment/redis -n hirrapp
    ```
  - Rate limiting continues operating safely in-memory; no fail-open risk exists.

---

### Runbook 5: Kafka Consumer Lag & Event Processing Failures (`SEV-1`)

* **Symptoms**: Alert `HirrAppKafkaConsumerFailureSpike` firing; consumer group lag growing.
* **Mitigation**:
  - Inspect Dead Letter Queue (DLQ) messages for deserialization schema mismatch.
  - Scale consumer worker thread pool or consumer pod replicas.
  - Reset corrupted consumer offset to latest known-good checkpoint.

---

### Runbook 6: JVM Heap Memory Exhaustion Risk (`SEV-1`)

* **Symptoms**: Alert `HirrAppJvmHeapExhaustionRisk` firing; JVM heap utilization > 90%.
* **Mitigation**:
  - Trigger rolling pod restart before OutOfMemoryError crashes instances:
    ```bash
    kubectl rollout restart deployment/hirrapp-backend -n hirrapp
    ```
  - Review memory dump in staging to identify unbounded collections or large in-memory report generation.

---

## 4. Blameless Post-Incident Review Template

```markdown
# Blameless Post-Incident Review: [INC-XXXXX]

## 1. Executive Summary
- Incident ID: INC-XXXXX
- Severity: SEV-1 / SEV-2
- Impact Duration: XX minutes
- User Impact: Summary of affected users, tenants, and transactions.

## 2. Chronological Timeline (UTC)
- 14:02 - Alert HirrAppDatabasePoolSaturation triggered.
- 14:05 - Incident Commander declared SEV-1.
- 14:12 - Root cause identified as unindexed query lock.
- 14:18 - Hotfix index applied; pool utilization normalized.
- 14:25 - Error rate returned to 0.0%; incident marked RESOLVED.

## 3. Contributing Factors & Root Cause Analysis
- Direct Cause:
- Contributing Environmental Factors:
- Why Detection Did Not Trigger Sooner:

## 4. Corrective Action Items
| Action Item | Owner | Priority | Target Completion Date |
|---|---|---|---|
| Add missing composite index | DBA Lead | High | YYYY-MM-DD |
| Tune HikariCP connection timeout | SRE Lead | Medium | YYYY-MM-DD |
```
