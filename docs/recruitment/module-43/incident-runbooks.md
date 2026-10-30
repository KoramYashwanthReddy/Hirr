# HirrApp Module 43: Operational Incident Response Runbooks

## 1. Principles of Operational Incident Response

1. **Safety First:** Never execute destructive commands (`DROP TABLE`, `TRUNCATE`, `rm -rf`, kill -9 without dump) as initial response actions.
2. **Preserve State & Evidence:** Capture thread dumps, heap memory states, or error log snippets before restarting services.
3. **Tenant & Data Invariants:** Never bypass tenant isolation or disable security filters to "fix" an operational incident.
4. **Graduated Escalation:** Follow the defined escalation paths based on incident severity.

---

## 2. Standard Incident Runbooks (12 Scenarios)

### Runbook 01: Application Unavailable or Failing Readiness Checks
* **Symptoms:** Ingress load balancer returning HTTP 502/503; Kubernetes pods reporting unready.
* **Observable Evidence:** `/actuator/health/readiness` returns `{"status":"DOWN"}`.
* **Initial Checks:**
  1. Inspect `/actuator/health/liveness` — if liveness is `UP`, the JVM is running normally; problem is an external dependency.
  2. Inspect readiness details for `databaseConnectivity` or `recruitmentStorage`.
* **Safe Diagnostic Commands:**
  ```bash
  curl -i http://localhost:8080/actuator/health/readiness
  curl -i http://localhost:8080/actuator/health/liveness
  ```
* **Likely Causes:** PostgreSQL database connection loss or Hikari pool exhaustion.
* **Mitigation Options:** Do NOT restart application if DB is down; verify database host accessibility. Once DB recovers, readiness automatically returns to `UP`.
* **Recovery Verification:** `/actuator/health/readiness` returns HTTP 200 with `{"status":"UP"}`.
* **Escalation Criteria:** Readiness down for > 3 minutes; escalate to Database SRE on-call.

---

### Runbook 02: PostgreSQL Connection Failures
* **Symptoms:** Application logs flooding with `PSQLException: Connection refused` or `CannotGetJdbcConnectionException`.
* **Observable Evidence:** `RecruitmentSubsystemHealthIndicator` returns `DOWN`; all API calls return 500.
* **Initial Checks:** Check PostgreSQL server status on port 5432.
* **Safe Diagnostic Commands:**
  ```powershell
  Test-NetConnection -ComputerName localhost -Port 5432
  Get-Service -Name postgresql*
  ```
* **Likely Causes:** PostgreSQL service stopped, network partition, firewall blocking port 5432, or max connections reached on PostgreSQL server.
* **Mitigation Options:** Restart the PostgreSQL service safely; verify `pg_hba.conf` and credentials.
* **Recovery Verification:** Database responds to query; application connection pool re-establishes connections automatically.
* **Escalation Criteria:** Database outage exceeds 5 minutes; invoke Primary DBA.

---

### Runbook 03: Database Connection Pool Saturation
* **Symptoms:** High request latency, `SQLTransientConnectionException: HikariPool-1 - Connection is not available, request timed out after 30000ms`.
* **Observable Evidence:** Metric `hikaricp_connections_pending > 0`, pool utilization = 100%.
* **Initial Checks:** Inspect active long-running queries in PostgreSQL:
  ```sql
  SELECT pid, now() - pg_stat_activity.query_start AS duration, query, state 
  FROM pg_stat_activity 
  WHERE state != 'idle' ORDER BY duration DESC;
  ```
* **Likely Causes:** Slow unindexed queries, long-running transactions blocking connection release, or N+1 queries.
* **Mitigation Options:** Terminate stalled query via `SELECT pg_cancel_backend(pid);`.
* **Recovery Verification:** `hikaricp_connections_pending` drops to 0; connection acquire time < 20ms.
* **Escalation Criteria:** Pool saturation recurs after query cancellation.

---

### Runbook 04: Redis Connectivity Failures
* **Symptoms:** Redis connection warnings in log: `Unable to connect to localhost:6379`.
* **Observable Evidence:** `hyrrapp_redis_connection_state` = 0; health detail `cacheSubsystem: IN_MEMORY_FALLBACK`.
* **Initial Checks:** Check Redis process status (`redis-cli ping` or Windows service).
* **Likely Causes:** Redis server down, port 6379 blocked, or OOM eviction.
* **Mitigation Options:** System automatically fails open and shifts rate-limiting and session caches to local concurrent memory. Restart Redis service when possible; system reconnects without application restart.
* **Recovery Verification:** `hyrrapp_redis_connection_state` returns to 1; health indicator reports `REDIS_CONNECTED`.
* **Escalation Criteria:** Extended Redis outage in multi-node clustered deployment.

---

### Runbook 05: Elevated API Latency or Error Rate
* **Symptoms:** API p95 latency > 500ms; HTTP 5xx error rate > 2%.
* **Observable Evidence:** Metric `hyrrapp.http.requests.duration` p95 threshold breach; Alert `HirrAppP95LatencyDegraded`.
* **Initial Checks:** Filter operational logs:
  ```text
  grep "[RECRUITMENT-OP] status=ERROR" logs/hyrrapp-backend.log
  ```
* **Likely Causes:** Database locking, high garbage collection pauses, external webhook timeout.
* **Mitigation Options:** Identify slow endpoint by URI template tag; check if downstream mail or webhook service is hanging.
* **Recovery Verification:** p95 latency drops below 200ms; error rate < 0.5%.
* **Escalation Criteria:** Elevated error rate sustained for > 10 minutes.

---

### Runbook 06: Outbox Backlog Growth
* **Symptoms:** Events accumulating in `outbox_events` table; delayed candidate emails and webhook deliveries.
* **Observable Evidence:** Alert `RecruitmentOutboxBacklogSpike` firing; metric `hyrrapp.recruitment.outbox.backlog > 50`.
* **Initial Checks:** Inspect status of outbox poller scheduled job:
  ```sql
  SELECT status, count(*), min(created_at) FROM outbox_events GROUP BY status;
  ```
* **Likely Causes:** Outbox poller thread stalled, transient network issue preventing downstream publishing, or deadlocks on outbox table.
* **Mitigation Options:** Verify `ReliableOutboxEventPublisher` schedule; check if quarantine table has poisoned events.
* **Recovery Verification:** Outbox pending count drains to 0; alert auto-resolves.
* **Escalation Criteria:** Backlog exceeds 500 events or oldest event age > 15 minutes.

---

### Runbook 07: Repeated Event Consumer Failures
* **Symptoms:** Consumer inbox logging repeated transaction rollback; message broker retry count incrementing.
* **Observable Evidence:** Metric `hyrrapp.outbox.retries.total` spiking; log message `Consumer [hyrrapp-recruitment.*] failed`.
* **Initial Checks:** Inspect `consumer_inbox` table for failed delivery records and error messages.
* **Likely Causes:** Malformed event payload (schema mismatch) or target service resource lock.
* **Mitigation Options:** Dead-letter poison pill event if max retries exceeded; fix consumer deserializer if schema updated.
* **Recovery Verification:** Consumer processes subsequent events cleanly without rollbacks.
* **Escalation Criteria:** Critical domain event blocked for > 30 minutes.

---

### Runbook 08: Scheduled Job Failure
* **Symptoms:** Scheduled cleanup, outbox drain, or SLA calculation job missing executions.
* **Observable Evidence:** Job completion heartbeat missing; error logs with `@Scheduled` execution exceptions.
* **Initial Checks:** Check thread pool task scheduler logs: `grep -i "TaskScheduler" logs/hyrrapp.log`.
* **Likely Causes:** Unhandled runtime exception terminating scheduled loop or thread exhaustion in `ThreadPoolTaskScheduler`.
* **Mitigation Options:** Ensure scheduled methods wrap logic in `try/catch` (all HirrApp scheduled tasks implement top-level exception guards).
* **Recovery Verification:** Next scheduled run completes and logs execution summary.
* **Escalation Criteria:** Scheduled job fails 3 consecutive iterations.

---

### Runbook 09: Notification Delivery Degradation
* **Symptoms:** Candidates not receiving application confirmation or interview invitation emails.
* **Observable Evidence:** Metric `hyrrapp.recruitment.notifications.total{outcome="failed"}` increasing; warnings in `NotificationServiceImpl`.
* **Initial Checks:** Verify SMTP / Email provider credentials and connectivity.
* **Likely Causes:** SMTP authentication failure, rate limiting by email gateway, or invalid candidate email domain.
* **Mitigation Options:** Check email dead-letter table; verify external SMTP provider quota.
* **Recovery Verification:** Notification status returns to `DISPATCHED`; delivery latency < 5s.
* **Escalation Criteria:** Outgoing email provider offline for > 15 minutes.

---

### Runbook 10: Unexpected JVM Memory Growth
* **Symptoms:** JVM Heap utilization consistently climbing towards 90%; GC pause frequency increasing.
* **Observable Evidence:** Metric `jvm.memory.used` trending upward without dropping after Full GC; alert `HyrrAppHeapExhaustionRisk`.
* **Initial Checks:** Inspect heap allocation and identify top memory consumers:
  ```powershell
  jcmd <pid> GC.class_histogram | Select-Object -First 30
  ```
* **Likely Causes:** Unbounded in-memory collections, unevicted local cache entries, or unclosed file streams.
* **Mitigation Options:** Trigger memory cache eviction; restart rolling node if heap exceeds 95% to avoid hard crash.
* **Recovery Verification:** Heap usage returns below 60% after major collection cycle.
* **Escalation Criteria:** Heap fails to recover after forced GC.

---

### Runbook 11: Authentication or Authorization Error Spikes
* **Symptoms:** Flood of HTTP 401 or 403 responses.
* **Observable Evidence:** Surge in `hyrrapp.http.requests.total{status_class="4xx",uri="/api/auth/login"}` or `403` status.
* **Initial Checks:** Inspect client IP addresses and user agents in access logs for coordinated brute force attack.
* **Likely Causes:** Credential stuffing attack, expired JWT signing key, or frontend token storage corruption.
* **Mitigation Options:** Rate limiting filter engages automatically (10 failed attempts/min per IP); verify JWT signing key validity.
* **Recovery Verification:** Login error rate returns to normal baseline (< 5%).
* **Escalation Criteria:** Sustained volumetric DDoS or brute force attack.

---

### Runbook 12: Missing or Incomplete Telemetry
* **Symptoms:** Grafana dashboard panels showing `No Data`; Actuator metrics missing expected meters.
* **Observable Evidence:** `/actuator/metrics/hyrrapp.recruitment.*` returns 404 or empty measurements.
* **Initial Checks:** Check `/actuator/metrics` list; verify if `RecruitmentObservabilityMetrics` component initialized cleanly.
* **Likely Causes:** Spring context initialization failure of observability bean, or scraper configuration targeting wrong port/path.
* **Mitigation Options:** Verify `management.endpoints.web.exposure.include` in `application.yaml`; inspect Spring startup log for bean creation errors.
* **Recovery Verification:** All recruitment metric gauges, counters, and timers visible in `/actuator/metrics`.
* **Escalation Criteria:** Telemetry pipeline unavailable during production release.

