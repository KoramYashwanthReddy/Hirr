# Company Verification System — Operational Runbook & Incident Response

This runbook covers operational troubleshooting, alert response, failure recovery, and diagnostic procedures for the **Company Verification System** within HirrApp.

---

## 1. System Overview & Health Endpoints

- **Health Endpoint**: `GET /actuator/health`
- **Verification Operational Health**: `GET /api/v1/verification/health/operational` (Protected: `SYSTEM_ADMIN`)
- **Verification Alert Status**: `GET /api/v1/verification/health/alerts` (Protected: `SYSTEM_ADMIN`)
- **Prometheus Metrics**: `GET /actuator/prometheus` (Metrics prefixed: `verification_`)
- **Correlation ID Header**: `X-Correlation-ID` (propagated in logs through SLF4J MDC)

---

## 2. Standard Diagnostic & Safety Principles

1. **Never perform unverified direct database updates**: Manual `UPDATE company_verification_cases SET status = ...` without writing audit events corrupts verification state machines and downstream synchronization.
2. **Always inspect correlation IDs**: Trace `X-Correlation-ID` from the client request across application logs to isolate failures.
3. **Preserve idempotency keys**: In-flight retries of bulk actions or payments must not reuse keys for new payloads.
4. **Distinguish transient from permanent failures**: Transient network/DB timeouts should use exponential backoff; permanent validation errors must be dead-lettered or marked for human review.

---

## 3. Incident Scenarios & Procedures

### Scenario 1: Database Connectivity Failure
- **Observable Symptoms**: HTTP 503 errors, health check `db` and `verification.cases` reporting `DOWN`, connection refused logs.
- **Relevant Metrics & Logs**: `hikaricp.connections.acquire.time`, `verification_db_errors_total`, `PSQLException: Connection to localhost:5432 refused`.
- **Safe Diagnostic Steps**:
  1. Inspect PostgreSQL service: `systemctl status postgresql` or `Get-Service postgresql*`.
  2. Verify network reachability and port 5432 accessibility.
  3. Check PostgreSQL server logs for crash or max connection limits.
- **Recovery Procedure**:
  1. Restart/restore PostgreSQL service.
  2. HikariCP connection pool will automatically re-establish connections when DB becomes available.
  3. Verify application transitions back to `UP` via `GET /actuator/health`.
- **Actions NOT to Take**: Do not restart the application before the database is responsive, which could overwhelm startup checks.

---

### Scenario 2: Database Connection-Pool Saturation
- **Observable Symptoms**: HTTP 500/504 errors, logs showing `ConnectionTimeoutException: Connection is not available, request timed out after 30000ms`.
- **Relevant Metrics & Logs**: `hikaricp.connections.pending`, `hikaricp.connections.active == hikaricp.connections.max`.
- **Safe Diagnostic Steps**:
  1. Check long-running queries in PostgreSQL:
     ```sql
     SELECT pid, now() - pg_stat_activity.query_start AS duration, query, state 
     FROM pg_stat_activity 
     WHERE state != 'idle' ORDER BY duration DESC;
     ```
  2. Identify blocked transactions or locks on `company_verification_cases` or `verification_documents`.
- **Recovery Procedure**:
  1. Terminate orphaned backend query if stuck: `SELECT pg_terminate_backend(<pid>);`.
  2. If traffic surged, adjust `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE` safely within PostgreSQL server connection capacity.
- **Actions NOT to Take**: Do not kill PostgreSQL process forcefully (`kill -9`).

---

### Scenario 3: Background Job Backlog
- **Observable Symptoms**: Verification documents remain unprocessed, SLA notifications delayed, health indicator `verificationJobs.pendingJobs` high.
- **Relevant Metrics & Logs**: `verification.jobs.pending`, `verification.job.duration`, logs with `VerificationBackgroundJobScheduler`.
- **Safe Diagnostic Steps**:
  1. Query pending jobs in DB:
     ```sql
     SELECT job_type, status, count(*) 
     FROM verification_background_jobs 
     GROUP BY job_type, status;
     ```
  2. Check if worker threads are active or stalled.
- **Recovery Procedure**:
  1. Check if jobs have expired leases: `VerificationBackgroundJobService.recoverStuckJobs()` runs automatically every 5 minutes.
  2. Trigger manual job processing batch: `POST /api/v1/verification/jobs/process-batch` with authorized system token.
  3. Scale worker concurrency (`verification.jobs.worker-threads=8`).
- **Actions NOT to Take**: Do not delete pending job rows; this causes silent data loss.

---

### Scenario 4: Repeated Background Job Failures & Dead-Letter Growth
- **Observable Symptoms**: `verification.jobs.dead_letter` counter increasing, alerts triggered on `DeadLetterQueueGrowth`.
- **Relevant Metrics & Logs**: `verification_jobs_dead_letter_total`, `verification.job.failed.permanent`.
- **Safe Diagnostic Steps**:
  1. Query failed jobs and error messages:
     ```sql
     SELECT id, job_type, retry_count, last_error_message 
     FROM verification_background_jobs 
     WHERE status = 'DEAD_LETTER' ORDER BY updated_at DESC LIMIT 20;
     ```
  2. Inspect root cause (e.g., malformed PDF, invalid external response, missing file).
- **Recovery Procedure**:
  1. If defect is resolved, re-queue dead-letter jobs:
     ```sql
     UPDATE verification_background_jobs 
     SET status = 'PENDING', retry_count = 0, next_run_at = NOW() 
     WHERE id IN (...);
     ```
  2. If payload is permanently corrupt, acknowledge and archive job record with audit note.
- **Actions NOT to Take**: Do not blindly reset retry count without resolving underlying root cause.

---

### Scenario 5: Outbox Backlog & Status Synchronization Failure
- **Observable Symptoms**: Company verification status in `companies` table does not match `company_verification_cases.status`.
- **Relevant Metrics & Logs**: `verification.sync.pending`, `verification.sync.drift.detected`.
- **Safe Diagnostic Steps**:
  1. Check sync event backlog:
     ```sql
     SELECT status, count(*) FROM company_verification_sync_events GROUP BY status;
     ```
  2. Run drift detection query:
     ```sql
     SELECT c.id, c.verification_status, v.status 
     FROM companies c 
     JOIN company_verification_cases v ON c.id = v.company_id 
     WHERE c.verification_status::text != v.status::text;
     ```
- **Recovery Procedure**:
  1. Trigger status sync reconciliation:
     `POST /api/v1/verification/sync/reconcile` (or invoke `CompanyVerificationStatusSynchronizationService.reconcileDrift()`).
  2. Failed sync events are retried with exponential backoff up to 5 times before alerting.
- **Actions NOT to Take**: Do not disable outbox event processing; state inconsistency propagates to recruiter/job features.

---

### Scenario 6: Notification Delivery Failure (Email / In-App)
- **Observable Symptoms**: Users report not receiving verification submission, correction, or approval notices.
- **Relevant Metrics & Logs**: `email.delivery.failure`, `MailException`, `NotificationService`.
- **Safe Diagnostic Steps**:
  1. Check SMTP server connectivity / SendGrid API status.
  2. Verify notification queue table `email_messages` or `notifications`.
- **Recovery Procedure**:
  1. If SMTP server timed out, email dispatch background worker will retry pending emails.
  2. Verification decisions (Approve/Reject/Changes Requested) remain committed in DB even if notification delivery fails (graceful degradation with audit logged).
- **Actions NOT to Take**: Do not rollback verification approval if email delivery fails. Business decision must remain intact.

---

### Scenario 7: Document Storage Outage
- **Observable Symptoms**: Document upload fails with HTTP 500/503; document preview returns "file unavailable".
- **Relevant Metrics & Logs**: `verification.document.storage.error`, `StorageException`.
- **Safe Diagnostic Steps**:
  1. Verify disk space on volume hosting `/var/hyrrapp/storage` or S3/MinIO bucket health.
  2. Verify write permissions on storage directory.
- **Recovery Procedure**:
  1. Free disk space or restore storage cluster availability.
  2. Affected users can re-upload missing documents from their Verification Center dashboard.
- **Actions NOT to Take**: Do not mark document verification passed if document file could not be stored.

---

### Scenario 8: Redis Failure (Rate Limiting Fallback)
- **Observable Symptoms**: Redis connection warnings in logs (`RedisConnectionFailureException`).
- **Relevant Metrics & Logs**: `verification.ratelimit.redis.error`, fallback to in-memory `ConcurrentHashMap` rate limiting.
- **Safe Diagnostic Steps**:
  1. Verify Redis process / cluster: `redis-cli ping`.
  2. Verify network security groups and latency.
- **Recovery Procedure**:
  1. `VerificationSecurityConfig` automatically degrades to local in-memory token-bucket rate limiting upon Redis failure.
  2. Restart Redis service; client reconnection pool will reconnect automatically.
- **Actions NOT to Take**: Do not disable rate limiting entirely during Redis recovery.

---

### Scenario 9: Memory Pressure & Long-Running Export
- **Observable Symptoms**: High JVM heap utilization (>85%), prolonged GC pauses, export requests taking >30s.
- **Relevant Metrics & Logs**: `jvm.memory.used`, `jvm.gc.pause`, `verification.report.export.duration`.
- **Safe Diagnostic Steps**:
  1. Check active export queries: `SELECT * FROM verification_export_jobs WHERE status = 'PROCESSING'`.
  2. Streamed exports (CSV/Excel) use `PageRequest` batches of 500 rows to prevent OutOfMemoryError.
- **Recovery Procedure**:
  1. If an unbounded date range was requested, export enforces maximum 90-day window per request.
  2. Clean up expired export artifacts: `VerificationReportService.purgeExpiredExports()`.
- **Actions NOT to Take**: Do not load all historical verification cases into memory in a single `List<CompanyVerificationCase>`.

---

## 4. Operational Checklists

### Daily Morning Checks
- [ ] Review `GET /api/v1/verification/health/operational` for SLA breaches and unassigned cases.
- [ ] Check `GET /actuator/prometheus` for any rate of `verification_decisions_total{status="REJECTED"}` anomalies.
- [ ] Verify `verification_background_jobs` has 0 rows in `DEAD_LETTER` state for >24 hours.

### Pre-Deployment Verification
- [ ] Execute database migration dry-run (Flyway/Liquibase).
- [ ] Run full E2E test suite: `mvn test -Dtest=CompanyVerificationE2ETest`.
- [ ] Verify environment variables configured (`DB_HOST`, `DB_NAME`, `JWT_SECRET`, `STORAGE_PATH`).
- [ ] Ensure non-destructive forward schema changes only.
