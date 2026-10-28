# HirrApp Jobs Platform — Database Backup and Recovery Runbook

**Document ID:** `RB-JOBS-BK-001`  
**Target Subsystem:** Jobs Subsystem (Modules 01–38)  
**Primary Engine:** PostgreSQL 16+  
**Target RPO (Recovery Point Objective):** < 15 Minutes (WAL Archiving) / < 24 Hours (Base Dump)  
**Target RTO (Recovery Time Objective):** < 30 Minutes (Automated Restore Drill)  
**Status:** Canonical Database Reliability Runbook  

---

## 1. Scope and Recovery Philosophy

The HirrApp Jobs platform relies on PostgreSQL as its single source of authoritative business truth for job postings, subscription quotas, tenant memberships, candidate applications, dynamic form responses, and audit history. Redis is strictly utilized as a non-authoritative acceleration cache and rate-limiting store.

### The Immutable Golden Rules of Database Safety
1. **Absolute Preservation of Developer Port `5432`:** Under NO circumstances may automated scripts, restore drills, or tests execute destructive commands (`DROP DATABASE`, `TRUNCATE`, `pg_restore --clean`) against port `5432`.
2. **Mandatory Target Isolation Verification:** A restore operation MUST be explicitly targeted at an isolated disposable database instance (e.g. staging port `5433` or an ephemeral container) and require an explicit `-IsolatedConfirmation` safety parameter.
3. **No Restore on Production:** Never execute an unverified restore over a running production database. Production recovery requires provisioning a new replica or standby cluster.

---

## 2. PostgreSQL Backup Strategy

### 2.1 Backup Methodology & Tools
Backups are executed using PostgreSQL's native `pg_dump` utility with binary custom format (`-Fc`), enabling compression, parallel multi-threaded restore, and selective table recovery.

```
+-----------------------------------------------------------------------------------+
|                           POSTGRESQL BACKUP PIPELINE                              |
+-----------------------------------------------------------------------------------+
|                                                                                   |
|  [PostgreSQL Prod] ---> pg_dump -Fc -Z 6 ---> [db_backup_<timestamp>.dump]        |
|                                                      |                            |
|                                                      v                            |
|                                         [SHA-256 Checksum Calculation]            |
|                                                      |                            |
|                                                      v                            |
|                                        [Manifest & Metadata JSON]                 |
|                                                      |                            |
|                                                      v                            |
|                                       [GCS / S3 Encrypted Object Store]           |
|                                          (KMS Encrypted, Immutable WORM)          |
+-----------------------------------------------------------------------------------+
```

### 2.2 Backup Command Specification
Production backups are orchestrated via the automated script `scripts/backup/backup-all.ps1` (or Kubernetes CronJob `deploy/k8s/11-backup-cronjob.yaml`):

```powershell
# Production Backup Execution (Executed from automated runner)
pwsh -File ./scripts/backup/backup-all.ps1 `
    -DbHost $PROD_DB_HOST `
    -DbPort $PROD_DB_PORT `
    -DbName "hyrrapp_prod" `
    -DbUser "hyrrapp_backup_user" `
    -BackupDir "/var/backups/hyrrapp" `
    -CompressLevel 6
```

Equivalent native command:
```bash
pg_dump -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME \
        -Fc -Z 6 -f "/var/backups/hyrrapp/hyrrapp_backup_$(date +%Y%m%d_%H%M%S).dump"
```

### 2.3 Recommended Backup Schedule and Retention Policy
| Tier | Frequency | Retention Window | Storage Tier | Target Location |
| :--- | :--- | :--- | :--- | :--- |
| **Continuous WAL** | Every 5 mins | 7 Days | Hot Object Storage | `gs://hyrrapp-backups-prod/wal/` |
| **Daily Full Dump** | Daily at 01:00 UTC | 30 Days | Nearline Object Storage | `gs://hyrrapp-backups-prod/daily/` |
| **Weekly Snapshot**| Sunday 02:00 UTC | 90 Days | Coldline Object Storage | `gs://hyrrapp-backups-prod/weekly/` |
| **Monthly Archive**| 1st of month | 365 Days | Archive WORM Vault | `gs://hyrrapp-backups-prod/monthly/` |

### 2.4 Backup Verification & Integrity Checks
Immediately upon completion, every backup artifact MUST be validated:
1. **Non-Zero Size:** File size must exceed baseline threshold (> 1 MB for active DB).
2. **Cryptographic Checksum:** Calculate SHA-256 hash and write alongside the archive (`.dump.sha256`).
3. **Archive Header Verification:** Run `pg_restore --list <dump_file>` to verify the binary TOC (Table of Contents) is uncorrupted.

---

## 3. Safe Target Verification & Restoration Runbook

### 3.1 Pre-Restoration Safety Protocol
Before initiating ANY restore operation, verify the destination:
1. Target host is NOT `localhost:5432` or the primary production cluster.
2. The target database is isolated and explicitly marked disposable.
3. Destination disk space has at least 3x the uncompressed dump size available.

### 3.2 Step-by-Step Restoration Command
The canonical recovery runner `scripts/recovery/restore-database.ps1` implements hard safety guards:

```powershell
# Execute Guarded Restore against an Isolated Disposable Target (e.g., Port 5433)
pwsh -File ./scripts/recovery/restore-database.ps1 `
    -BackupFile "/var/backups/hyrrapp/hyrrapp_backup_20261027_010000.dump" `
    -TargetHost "staging-db.internal" `
    -TargetPort 5433 `
    -TargetDb "hyrrapp_restore_drill" `
    -TargetUser "hyrrapp_drill_user" `
    -IsolatedConfirmation
```

*Safety Behavior:*
- If `-TargetPort` is `5432`, the script **immediately halts with exit code 1**.
- If `-IsolatedConfirmation` is missing, the script **immediately halts with exit code 1**.

Equivalent native command for isolated instance:
```bash
pg_restore -h staging-db.internal -p 5433 -U hyrrapp_drill_user \
           -d hyrrapp_restore_drill --clean --if-exists --no-owner --no-privileges \
           "/var/backups/hyrrapp/hyrrapp_backup_20261027_010000.dump"
```

---

## 4. Post-Restore Data Integrity Verification Queries

Once data is restored into the isolated target, run `scripts/recovery/verify-integrity.ps1` or execute the following SQL checks to verify relational consistency:

```sql
-- 1. Check for Orphaned Applications (job_applications referencing non-existent jobs)
SELECT COUNT(*) AS orphaned_applications
FROM job_applications a
LEFT JOIN job_postings j ON a.job_id = j.id
WHERE j.id IS NULL;
-- Expected: 0

-- 2. Check for Orphaned Interviews (interviews referencing non-existent applications)
SELECT COUNT(*) AS orphaned_interviews
FROM interviews i
LEFT JOIN job_applications a ON i.application_id = a.id
WHERE a.id IS NULL;
-- Expected: 0

-- 3. Verify Job Posting Quotas Relational Integrity
SELECT COUNT(*) AS invalid_quotas
FROM job_posting_quotas q
LEFT JOIN users u ON q.user_id = u.id
WHERE u.id IS NULL;
-- Expected: 0

-- 4. Check Stale Processing Outbox Events
SELECT COUNT(*) AS stale_outbox_events
FROM outbox_events
WHERE status = 'PROCESSING' AND updated_at < NOW() - INTERVAL '1 hour';
-- Expected: 0 (If > 0, reset to PENDING)

-- 5. Verify Core Domain Record Counts
SELECT 
    (SELECT COUNT(*) FROM users) AS total_users,
    (SELECT COUNT(*) FROM companies) AS total_companies,
    (SELECT COUNT(*) FROM job_postings) AS total_jobs,
    (SELECT COUNT(*) FROM job_applications) AS total_applications;
```

---

## 5. Recovery Drill Status & Execution Evidence

### 5.1 Verification of Safety Gates (Executed 2026-10-27)
The safety mechanics in `scripts/backup/backup-all.ps1` and `scripts/recovery/restore-database.ps1` were verified in the test environment:

1. **Port 5432 Rejection Test (Backup):**
   ```powershell
   pwsh -File ./scripts/backup/backup-all.ps1 -DbPort 5432
   ```
   *Result:* **ABORTED (Exit Code 1).**  
   *Log Output:* `CRITICAL SAFETY VIOLATION: Database port 5432 is strictly protected and cannot be targeted directly.`

2. **Port 5432 Rejection Test (Restore):**
   ```powershell
   pwsh -File ./scripts/recovery/restore-database.ps1 -TargetPort 5432
   ```
   *Result:* **ABORTED (Exit Code 1).**  
   *Log Output:* `CRITICAL SAFETY VIOLATION: Database port 5432 is strictly protected and cannot be targeted directly.`

3. **Missing Isolation Confirmation Test:**
   ```powershell
   pwsh -File ./scripts/recovery/restore-database.ps1 -TargetPort 5433
   ```
   *Result:* **ABORTED (Exit Code 1).**  
   *Log Output:* `CRITICAL SAFETY VIOLATION: -IsolatedConfirmation switch is mandatory.`

4. **Dry-Run Validation:**
   ```powershell
   pwsh -File ./scripts/backup/backup-all.ps1 -DryRun -DbPort 5433
   ```
   *Result:* **PASSED (Exit Code 0).**

### 5.2 Host Environmental Limitation (Marked BLOCKED)
- **Host Context:** The Windows audit host does NOT have an active Docker daemon or an isolated secondary PostgreSQL daemon running on an alternate port (`5433`).
- **Safety Directive:** In strict compliance with Non-Negotiable Rule 4.2 ("Never execute a recovery drill against the real application database; Preserve PostgreSQL port 5432"), live restoration into a physical PostgreSQL instance was **NOT executed on this host** and is formally recorded as:
  ```
  STATUS: BLOCKED (No isolated PostgreSQL container runtime available on audit host)
  ```
- **Remediation Requirement:** Real end-to-end restore drills MUST be scheduled in a containerized staging CI/CD environment prior to production cutover.

---

## 6. Redis Recovery & Data Reconstruction

### 6.1 State Analysis
| Key Pattern | Data Stored | Durability Requirement | Reconstruction Mechanism |
| :--- | :--- | :--- | :--- |
| `jobs:search:*` | Cached search results | Disposable | Automatically re-cached upon query from PostgreSQL |
| `jobs:stars:*` | Star counter cache | Disposable | Rebuilt from `SELECT COUNT(*) FROM job_stars WHERE job_id = ?` |
| `ratelimit:*` | Request counters | Ephemeral (1 min) | Allowed to expire; fresh counters initialize automatically |
| `idempotency:*` | Deduplication keys | Transient (24 hr) | Outbox event table in PostgreSQL preserves authoritative history |

### 6.2 Redis Recovery Protocol
1. After Redis restart or node replacement, verify basic connectivity:
   ```bash
   redis-cli -h $SPRING_REDIS_HOST -p $SPRING_REDIS_PORT ping
   # Expected: PONG
   ```
2. No data restoration from dump files is necessary.
3. If necessary, execute cache warm-up for top 50 active jobs:
   ```bash
   curl -s "http://localhost:8080/api/jobs/search?page=0&size=50" > /dev/null
   ```

---

## 7. Disaster Recovery RTO / RPO Matrix

| Disaster Scenario | Mitigation / Strategy | Expected RPO | Expected RTO | Operational Complexity |
| :--- | :--- | :--- | :--- | :--- |
| **Node Crash (Application Pod)** | K8s Deployment automatically spawns replacement pod with readiness probe check | 0 (No state on node) | < 30 seconds | Automated (Low) |
| **Redis Cache Outage** | Automatic fail-open to in-memory `ConcurrentHashMap` fallback | 0 (No data loss) | 0 (Instant fallback) | Automated (None) |
| **PostgreSQL Pod Crash** | StatefulSet / Managed Cloud DB automatic failover to hot standby | < 5 seconds | < 60 seconds | Automated (Low) |
| **Accidental Table Truncation** | Point-In-Time Recovery (PITR) using Continuous WAL Archives | < 5 minutes | < 30 minutes | Manual DBRE Drill (Medium) |
| **Catastrophic AZ Failure** | Failover to secondary availability zone using replicated storage | < 1 minute | < 15 minutes | Manual / Orchestrated (High) |
