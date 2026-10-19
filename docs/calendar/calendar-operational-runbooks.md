# HIRRAPP CALENDAR OPERATIONAL RUNBOOKS & SRE INCIDENT PLAYBOOKS

## Overview
This document contains the standard operating procedures (SOPs), incident diagnostic trees, mitigation playbooks, and disaster recovery runbooks for the HirrApp Calendar and Interview Scheduling platform.

---

### RUNBOOK 1: Calendar API Latency & 5xx Error Rate Spikes
* **Severity:** SEV-1 (if > 5% error rate), SEV-2 (if p95 latency > 2000ms).
* **Detection:** Prometheus alert `CalendarApiHighErrorRate` or `CalendarApiElevatedLatency`.
* **Diagnostics:**
  1. Check endpoint-specific breakdown: `/api/v1/calendars`, `/api/v1/calendar-events`, `/api/v1/calendar/availability`.
  2. Inspect HikariCP connection pool metrics (`hikaricp.connections.active`, `hikaricp.connections.pending`).
  3. Inspect JVM heap utilization and garbage collection pause durations.
* **Mitigation:**
  1. Scale application instances horizontally behind the load balancer.
  2. Verify that long-running reporting or analytics exports are routed to background workers.
  3. If database thread starvation is detected, adjust HikariCP connection timeout or optimize slow range queries.

---

### RUNBOOK 2: High Concurrency Scheduling Conflicts & Double-Booking
* **Severity:** SEV-2.
* **Detection:** Micrometer counter `calendar.scheduling.conflicts.total` spiking or user-reported overlapping appointments.
* **Diagnostics:**
  1. Inspect `CalendarEventServiceImpl.createEvent`: confirm `idempotencyKey` is supplied by client to prevent duplicate submissions.
  2. Verify database optimistic lock versioning (`@Version Long version` on `CalendarEvent`).
  3. Execute `CalendarAvailabilityService.validateNoConflicts` query to inspect concurrent slot allocation.
* **Mitigation:**
  1. Enforce client-side idempotency keys for automated booking integrations.
  2. Advise clients to adopt exponential backoff with jitter on HTTP 409 Conflict responses.

---

### RUNBOOK 3: Reminder Queue Backlog & Worker Recovery
* **Severity:** SEV-2.
* **Detection:** `CalendarHealthIndicator` reports `pendingReminders > 500` or `schedulerConsecutiveFailures >= 5`.
* **Diagnostics:**
  1. Check `CalendarReminderScheduler.runScheduledReminderJob` status.
  2. Inspect database for stuck reminders:
     `SELECT id, status, last_attempt_at FROM calendar_reminders WHERE status = 'PROCESSING' AND last_attempt_at < NOW() - INTERVAL '5 minutes';`
* **Mitigation:**
  1. Trigger manual recovery: `CalendarReminderScheduler.recoverStaleProcessingReminders()` transitions stuck jobs to `RETRY_PENDING`.
  2. If notification provider is timing out, circuit breaker activates and rate limits outbound dispatch.

---

### RUNBOOK 4: External Sync Outage & Circuit Breaker Activation
* **Severity:** SEV-3 (degraded external sync; local scheduling unaffected).
* **Detection:** `CalendarDegradationService` trips circuit breaker to `CIRCUIT_OPEN` after 5 consecutive provider failures.
* **Diagnostics:**
  1. Query circuit breaker status: `GET /api/v1/calendar/operations/health`.
  2. Inspect provider status pages (Google Workspace Status, Microsoft 365 Service Health).
  3. Verify provider OAuth refresh tokens via `CalendarConnectionRepository`.
* **Mitigation:**
  1. Circuit breaker fast-fails external network calls to protect application thread pools.
  2. Local events continue to be scheduled normally.
  3. Once provider recovers, execute `POST /api/v1/calendar/operations/circuit-breaker/reset` to resume background sync.

---

### RUNBOOK 5: Workflow Automation Failure & Dead-Letter Processing
* **Severity:** SEV-3.
* **Detection:** Automation execution failures logged with severity `HIGH` or alert `CalendarAutomationFailureRate`.
* **Diagnostics:**
  1. Inspect `automation_executions` table for failed runs:
     `SELECT id, rule_id, status, error_message FROM automation_executions WHERE status = 'FAILED' ORDER BY executed_at DESC LIMIT 50;`
* **Mitigation:**
  1. Validate rule conditions against action allowlist.
  2. Verify that tenant scope (`company_id`) matches actor context.
  3. Replay failed executions via automation retry worker.

---

### RUNBOOK 6: Database Connection Exhaustion & Locking Diagnostics
* **Severity:** SEV-1.
* **Detection:** `HikariPool-1 - Connection is not available, request timed out after 30000ms`.
* **Diagnostics:**
  1. Run PostgreSQL lock diagnosis:
     `SELECT pid, age(clock_timestamp(), query_start), usename, query, state FROM pg_stat_activity WHERE state != 'idle' AND query LIKE '%calendar%' ORDER BY query_start;`
  2. Check for uncommitted transactions or slow external calls held inside transactional boundaries.
* **Mitigation:**
  1. Terminate blocking backend queries if deadlock is observed.
  2. Ensure external HTTP requests are NEVER performed within `@Transactional` methods.

---

### RUNBOOK 7: Disaster Recovery, Backup Restoration & Verification
* **Severity:** SEV-1 (Catastrophic site/database loss).
* **Target Objectives:** RTO = 15 minutes, RPO = 5 minutes.
* **Restoration Procedure:**
  1. Isolate primary database and engage SRE bridge.
  2. Locate latest continuous WAL archive and differential point-in-time snapshot.
  3. Restore PostgreSQL cluster to target recovery environment.
  4. Verify schema migration status (V1_1 through V44_1).
  5. Run automated referential integrity check:
     `POST /api/v1/calendar/operations/dr/verify-backup`
  6. Verify zero orphaned events, zero orphaned participants, and valid AES-256-GCM token encryption keys.
  7. Run post-recovery verification smoke test suite.
  8. Cut over DNS / load balancer traffic to restored cluster.

---

### RUNBOOK 8: Security & Cross-Tenant Incident Containment
* **Severity:** SEV-1.
* **Detection:** `CalendarSecurityAuditServiceImpl` records `CROSS_TENANT_ACCESS_BLOCKED` or `SECURITY_VIOLATION`.
* **Diagnostics:**
  1. Inspect audit logs: `GET /api/v1/calendar/admin/audit-logs?outcome=DENIED`.
  2. Identify compromised credentials, user sessions, or targeted tenant IDs.
* **Mitigation:**
  1. Invalidate compromised user JWT sessions immediately.
  2. Rotate `${hyrrapp.jwt.secret}` and external OAuth provider client secrets.
  3. Confirm that backend tenant isolation prevented any unauthorized data transmission.

---

### RUNBOOK 9: Deployment Rollback & Zero-Downtime Migration Safety
* **Procedure:**
  1. If post-deployment error rate exceeds threshold within 10 minutes:
  2. Direct traffic to previous container release.
  3. Verify that database migrations are backward-compatible (non-destructive column additions and indexes only).
  4. Drain background reminder workers gracefully before terminating old pods.

---

### RUNBOOK 10: Operational Post-Deployment Smoke Verification Checklist
* [ ] Health check returns 200 OK: `GET /actuator/health` -> `status: UP`.
* [ ] Calendar subsystem operational: `GET /api/v1/calendar/operations/health`.
* [ ] Synthetic event creation succeeds.
* [ ] Conflict detection correctly flags overlapping slot.
* [ ] Reminder queue scheduler active (`lastSchedulerRun < 60s`).
* [ ] Circuit breakers for Google and Microsoft report `HEALTHY`.
* [ ] Backup verification integrity audit returns `SUCCESS`.
