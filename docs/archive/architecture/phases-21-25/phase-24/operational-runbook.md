# Module 24 — Operational Runbook & SRE Troubleshooting Guide

## 1. Overview & Operational Responsibilities

This runbook provides Site Reliability Engineers (SREs), DevOps, and platform administrators with instructions for monitoring, managing, and troubleshooting the background job scheduling service in HirrApp (`services/hyrrapp-notification-service`).

The service runs autonomously with built-in stale job recovery and exponential backoffs. However, prolonged downstream outages, network partitions, or worker node crashes require clear triage runbooks and operational procedures.

---

## 2. Key Monitoring Metrics & Alerting Thresholds

| Metric / Indicator | Query / Prometheus Metric | Warning Threshold | Critical Threshold | Severity & Impact |
|:---|:---|:---:|:---:|:---|
| **Stale Jobs Count** | `SELECT count(*) FROM scheduled_jobs WHERE status='RUNNING' AND lease_expires_at < NOW()` | $> 5$ for 2 min | $> 25$ for 5 min | **High**: Indicates worker crashes or hung tasks |
| **Pending Job Lag** | `SELECT count(*) FROM scheduled_jobs WHERE status='SCHEDULED' AND scheduled_at < NOW() - INTERVAL '5 minutes'` | $> 50$ | $> 200$ | **Medium**: Workers cannot keep up with schedule |
| **Terminal Failures**| `SELECT count(*) FROM scheduled_jobs WHERE status='FAILED' AND updated_at > NOW() - INTERVAL '15 minutes'` | $> 10$ | $> 50$ | **High**: Downstream provider error or auth failure |
| **Retry Queue Size** | `SELECT count(*) FROM scheduled_jobs WHERE status='RETRY_WAIT'` | $> 100$ | $> 500$ | **Medium**: Downstream transient rate-limiting |

---

## 3. Super Admin Notification Control Center UI

Module 24 exposes a dedicated management card within the **Super Admin Notification Control Center**:
- **Location**: `frontend/app/superadmin/notification-control-center/index.html` (Card 5: *Background Jobs, Distributed Scheduler & Stale Recovery*)
- **Controls Available**:
  1. **Quick Metrics Tiles**: Real-time display of Scheduled, Running, Retry Wait, Failed, and Stale Recovered job counts.
  2. **Run Scheduler Sweep**: Manually triggers immediate processing of all due jobs without waiting for the 5-second polling tick.
  3. **Recover Stale Jobs**: Manually invokes the lease sweeper to unstick any abandoned jobs from terminated pods.
  4. **Job Filter & Search**: Filter jobs by Status (`SCHEDULED`, `RUNNING`, `RETRY_WAIT`, `FAILED`, `CANCELLED`) and Tenant ID.
  5. **Direct Actions**: Instant *Cancel* or *Retry Now* for individual jobs in the table.

---

## 4. Operational Procedures & Runbooks

### 4.1 Procedure A: Emergency Stale Job Recovery (Pod Crash / OOM Storm)
**Symptom**: Alerts fire indicating multiple jobs are stuck in `RUNNING` status with expired leases after a Kubernetes node restart or OOM event.

**Action**:
1. Check the Super Admin Control Center UI. If stale count is $>0$, click **"Recover Stale Jobs"**.
2. Or invoke the administrative REST API directly:
   ```bash
   curl -X POST https://api.hyrrapp.internal/api/v1/admin/background-jobs/recovery \
     -H "Authorization: Bearer <SUPER_ADMIN_JWT>"
   ```
3. Verify recovery via response:
   ```json
   {
     "status": "RECOVERY_TRIGGERED",
     "message": "Stale job recovery executed successfully"
   }
   ```
4. Check database logs to confirm that reclaimed jobs have incremented `fencing_token` values and transitioned back to processing.

---

### 4.2 Procedure B: Downstream Email Provider Outage (SendGrid / AWS SES)
**Symptom**: Large surge in `RETRY_WAIT` jobs with `failure_classification = DOWNSTREAM_TIMEOUT` or `TRANSIENT_NETWORK`.

**Action**:
1. Confirm provider status (check provider status page or Module 22 failover status).
2. The scheduler will automatically apply exponential backoff (up to 1 hour with jitter).
3. **DO NOT** manually force retry while the provider is down, as this will trigger rate limits and exhaust worker threads.
4. Once provider health is restored, the sweeper will naturally drain the `RETRY_WAIT` queue.
5. If urgent VIP interview reminders were delayed during the window, use the UI to filter by `jobType = INTERVIEW_REMINDER` and click **"Retry Now"** on high-priority items.

---

### 4.3 Procedure C: Unwanted Job Cancellation (Cancelled Business Event)
**Symptom**: An interview or bulk campaign was created erroneously, and pending notifications must be aborted immediately.

**Action**:
1. If the target entity ID is known (e.g. `interview-987`), invoke the internal cancellation endpoint:
   ```bash
   curl -X POST "https://api.hyrrapp.internal/internal/v1/background-jobs/cancel-by-entity?entityType=INTERVIEW&entityId=interview-987&tenantId=tenant-corp" \
     -H "X-Internal-Service-Key: <SECRET_KEY>" \
     -H "X-Caller-Service: interview-service"
   ```
2. Or find the job in the Super Admin UI table and click **"Cancel"**, entering a clear operational reason (e.g. *"Cancelled per hiring manager request"*).

---

## 5. Database Maintenance & Port Configuration Safety

- **Production Port Safeguard**:
  HirrApp's local development and production environments run primary databases on port `5432`.
  Module 24 unit and integration tests run against ephemeral Testcontainers or isolated integration databases (e.g. port `5440`).
  **Never alter `src/main/resources/application.properties` to overwrite port 5432 with transient container configurations.**
- **Index Maintenance**:
  Verify periodically that the partial index `idx_scheduled_jobs_due` is actively used:
  ```sql
  EXPLAIN ANALYZE
  SELECT id FROM scheduled_jobs
  WHERE status IN ('SCHEDULED', 'RETRY_WAIT')
    AND scheduled_at <= NOW()
  ORDER BY priority DESC, scheduled_at ASC
  LIMIT 50;
  ```
  Ensure query plans utilize `Index Scan using idx_scheduled_jobs_due`.

