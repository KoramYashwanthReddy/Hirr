# PostgreSQL Backup & Restoration Architecture

## 1. Architectural Philosophy & Safety Gates

PostgreSQL backup and restoration in the HirrApp Notification microservice is governed by strict, non-negotiable safety gates designed to eliminate data corruption, accidental production overwrites, and destructive schema drops.

### 1.1 Non-Negotiable Safety Invariants
1. **Canonical Port 5432**: The live production service connects strictly to canonical port **5432**.
2. **Zero Schema Destruction Without Isolated Target Confirmation**:
   No restore command or automated script may execute against any target without explicit verification (`-IsolatedConfirmation` parameter).
3. **Cryptographic Checksum Verification**:
   Every backup artifact must generate a `manifest.json` containing SHA-256 cryptographic signatures. No restoration is permitted without pre-flight SHA-256 validation.
4. **Non-Empty Dump Validation**:
   Any dump file with 0 bytes is strictly rejected prior to invoking database restoration tools.

---

## 2. Backup Pipeline Architecture

```mermaid
flowchart LR
    A[(PostgreSQL Port 5432)] -->|pg_dump -F c| B[Compressed Archive .dump]
    B -->|SHA-256 Hash Engine| C[Compute SHA-256]
    C -->|Table Telemetry| D[Compile manifest.json]
    D -->|Package| E[Encrypted Storage Tier /data/backups]
```

### 2.1 Manifest Schema Specification
Each backup directory (`./data/backups/notification-backup-<timestamp>`) contains:
- `hyrrapp_notification.dump`: PostgreSQL custom binary format (`-F c`).
- `manifest.json`: Cryptographic and structural metadata.

```json
{
  "backupId": "notification-backup-20261101_002310",
  "databaseName": "hyrrapp_notification",
  "port": 5432,
  "host": "localhost",
  "createdAt": "2026-11-01T00:23:10Z",
  "schemaVersion": "V38_1",
  "checksumSha256": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
  "dumpSizeBytes": 2489120,
  "tableCounts": {
    "notifications": 14205,
    "notification_delivery_records": 18920,
    "notification_policies": 14,
    "scheduled_jobs": 430
  },
  "status": "COMPLETED"
}
```

---

## 3. Automated Scripts & Operational Commands

### 3.1 Backup Execution: `backup-notification-database.ps1`
Location: `scripts/recovery/backup-notification-database.ps1`

- **Dry-run validation**:
  ```powershell
  powershell.exe -ExecutionPolicy Bypass -File "scripts/recovery/backup-notification-database.ps1" -DryRun
  ```
- **Configuration-only pre-flight check**:
  ```powershell
  powershell.exe -ExecutionPolicy Bypass -File "scripts/recovery/backup-notification-database.ps1" -ValidateOnly
  ```
- **Live backup execution**:
  ```powershell
  powershell.exe -ExecutionPolicy Bypass -File "scripts/recovery/backup-notification-database.ps1" -DbPort 5432 -DbName "hyrrapp_notification"
  ```

### 3.2 Restoration Execution: `restore-notification-database.ps1`
Location: `scripts/recovery/restore-notification-database.ps1`

- **Safety Gate Demonstration (Aborts immediately without confirmation)**:
  ```powershell
  powershell.exe -ExecutionPolicy Bypass -File "scripts/recovery/restore-notification-database.ps1" `
    -BackupDir "./data/backups/notification-backup-20261101_002310" `
    -TargetHost "localhost" -TargetPort 5432 -TargetDb "hyrrapp_notification_dr"
  # Output: SAFETY ABORT: Restoration requires explicit -IsolatedConfirmation switch!
  ```
- **Dry-run plan validation**:
  ```powershell
  powershell.exe -ExecutionPolicy Bypass -File "scripts/recovery/restore-notification-database.ps1" `
    -BackupDir "./data/backups/notification-backup-20261101_002310" `
    -TargetHost "localhost" -TargetPort 5432 -TargetDb "hyrrapp_notification_dr" `
    -IsolatedConfirmation -DryRun
  ```
- **Authorized restoration into isolated target**:
  ```powershell
  powershell.exe -ExecutionPolicy Bypass -File "scripts/recovery/restore-notification-database.ps1" `
    -BackupDir "./data/backups/notification-backup-20261101_002310" `
    -TargetHost "localhost" -TargetPort 5432 -TargetDb "hyrrapp_notification_dr" `
    -IsolatedConfirmation
  ```

---

## 4. In-Application Validation Engine

The `PostgreSqlRestorationValidator` component validates:
1. `validateBackup(metadata, dumpBytes)`: Ensures manifest fields are populated, file is non-empty, and calculated SHA-256 matches expected checksum.
2. `evaluateRestorationSafety(targetHost, targetPort, targetDb, isolatedConfirmation)`: Enforces that the target host, port, and database are explicitly specified and verified as an isolated sandbox before allowing any recovery orchestrator to proceed.

