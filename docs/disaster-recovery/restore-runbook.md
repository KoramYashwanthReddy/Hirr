# HirrApp Guarded Restoration & Disaster Recovery Runbook

## 1. Scope & Execution Principles

This runbook defines the authoritative, step-by-step procedure for executing database and document restorations in **HirrApp** (`careertrack-backend`).

> [!CAUTION]
> **NON-NEGOTIABLE SAFETY GATE**:
> **Never connect to, query, modify, migrate, seed, or restore against PostgreSQL on port 5432.**
> Restoration commands and scripts must explicitly refuse any target utilizing port 5432. All recovery testing and pre-cutover validation must execute against verified disposable environments on alternative ports (e.g. port 5433).

---

## 2. Controlled 16-Step Recovery Workflow

```
[Phase A: Verification & Authorization]
  1. Incident Declaration & Lead Architect Recovery Authorization
  2. Component Isolation & Blast Radius Identification
  3. Valid Backup Candidate Selection (Inspecting manifest.json)
  4. Cryptographic SHA-256 Checksum Verification
  5. KMS Decryption Key Verification
         |
         v
[Phase B: Target Environment Validation]
  6. Destination Environment Safety Verification (Check Host, Port != 5432)
  7. Explicit Confirmation of Isolated Sandbox Status
         |
         v
[Phase C: Artifact Restoration]
  8. Execute Database Restoration (pg_restore / PITR)
  9. Execute Document Storage Restoration (tar -xzf / Expand-Archive)
         |
         v
[Phase D: Reconciliation & Sanity Checks]
  10. Database Relational Integrity Reconciliation Queries
  11. Transactional Outbox State Reset (PROCESSING -> PENDING)
  12. Application Compatibility & Migration Status Check
  13. IAM, Spring Security & Tenant Isolation Validation
  14. Automated Smoke Tests Execution
         |
         v
[Phase E: Evaluation & Cutover]
  15. Recovery Duration (RTO) Measurement & Sign-Off
  16. Executive Approval Prior to Live Traffic Redirection
```

---

## 3. Step-by-Step Restoration Commands

### Step 3.1: Verify Backup Manifest and SHA-256 Checksums
Before initiating restore, inspect `manifest.json` and verify the cryptographic integrity of artifacts:
```powershell
# PowerShell verification
$BackupDir = "./data/backups/backup-20261025_020000"
$Manifest = Get-Content (Join-Path $BackupDir "manifest.json") | ConvertFrom-Json
$DumpFile = Join-Path $BackupDir "hyrrapp_db.dump"
$ComputedHash = (Get-FileHash -Path $DumpFile -Algorithm SHA256).Hash.ToLower()

Write-Host "Expected SHA-256: $($Manifest.artifacts[0].sha256)"
Write-Host "Computed SHA-256: $ComputedHash"
if ($ComputedHash -ne $Manifest.artifacts[0].sha256) {
    throw "Artifact checksum mismatch! Restore aborted."
}
```

### Step 3.2: Execute Guarded Database Restoration
Run the guarded restoration script targeting the isolated disposable instance:
```powershell
.\scripts\recovery\restore-database.ps1 `
    -BackupDir "./data/backups/backup-20261025_020000" `
    -TargetHost "localhost" `
    -TargetPort 5433 `
    -TargetDb "hyrrapp_restored" `
    -IsolatedConfirmation
```

*(Or via Bash)*:
```bash
pg_restore -h localhost -p 5433 -U hyrrapp_user -d hyrrapp_restored -v --clean ./data/backups/backup-20261025_020000/hyrrapp_db.dump
```

### Step 3.3: Restore Uploaded Resumes & Verification Documents
Extract the synchronized document archive to the application data volume:
```bash
mkdir -p /app/data/storage
tar -xzf ./data/backups/backup-20261025_020000/documents.tar.gz -C /app/data/storage
```

---

## 4. Post-Restoration Reconciliation Queries

Execute [verify-integrity.ps1](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/scripts/recovery/verify-integrity.ps1) or run the SQL checks below to ensure zero orphaned records and reset event processing:

1. **Verify Calendar & Interview Relational Integrity**:
   ```sql
   SELECT i.id AS interview_id, i.calendar_event_id 
   FROM interviews i 
   LEFT JOIN calendar_events e ON i.calendar_event_id = e.id 
   WHERE i.calendar_event_id IS NOT NULL AND e.id IS NULL;
   ```
   *Expected Result: 0 rows.*

2. **Verify Job Application Foreign Key Integrity**:
   ```sql
   SELECT a.id AS application_id, a.job_id 
   FROM job_applications a 
   LEFT JOIN jobs j ON a.job_id = j.id 
   WHERE a.job_id IS NOT NULL AND j.id IS NULL;
   ```
   *Expected Result: 0 rows.*

3. **Reset Stale Transactional Outbox State**:
   ```sql
   UPDATE transactional_outbox 
   SET status = 'PENDING' 
   WHERE status = 'PROCESSING';
   ```

4. **Reset Calendar Reminders State**:
   ```sql
   UPDATE calendar_reminders 
   SET status = 'RETRY_PENDING', next_retry_at = CURRENT_TIMESTAMP 
   WHERE status = 'PROCESSING';
   ```

---

## 5. Point-in-Time Recovery (PITR) Procedure

For scenarios involving accidental data deletion or schema corruption at a known timestamp:
1. Identify the target recovery timestamp (e.g., `2026-10-25 14:22:00 UTC`).
2. Provision a new isolated database instance on port 5433.
3. Restore the base physical snapshot from before the target timestamp.
4. Configure PostgreSQL recovery settings in `postgresql.conf` / `recovery.signal`:
   ```ini
   restore_command = 'cp /app/wal_archive/%f %p'
   recovery_target_time = '2026-10-25 14:22:00 UTC'
   recovery_target_action = 'promote'
   ```
5. Start PostgreSQL and monitor server log for `archive recovery complete`.
6. Run reconciliation queries and smoke test suite before redirecting backend connections.
