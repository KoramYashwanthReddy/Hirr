# HirrApp Enterprise Backup Policy & Architecture

## 1. Scope & Core Objectives

This policy governs the creation, verification, storage, encryption, and lifecycle retention of backups across **HirrApp** (`careertrack-backend`).

The objective is to ensure business continuity and zero unrecoverable data loss in the event of hardware failure, catastrophic datacenter outage, accidental deletion, ransomware attack, or database corruption.

---

## 2. Backup Strategy & Methods

### 2.1 Primary PostgreSQL Database Backups
1. **Full Logical Backups (`pg_dump`)**:
   - **Format**: Custom binary compressed format (`-F c -b -v`).
   - **Frequency**: Executed daily at 02:00 UTC via the Kubernetes CronJob `hirrapp-backup-cronjob`.
   - **Scope**: All public schema tables, sequences, indexes, and constraints. Excludes ephemeral caching tables if populated.
   - **Command Convention**:
     ```bash
     pg_dump -h "${DB_HOST}" -p "${DB_PORT}" -U "${DB_USER}" -d "${DB_NAME}" -F c -b -v -f "${TARGET_DIR}/hyrrapp_db.dump"
     ```
2. **Table-Specific Pre-Migration Archival**:
   - Prior to executing irreversible DDL migrations on critical domains (Billing, Interviews, Applications), a targeted snapshot is generated:
     ```bash
     pg_dump -h "${DB_HOST}" -p "${DB_PORT}" -U "${DB_USER}" -d "${DB_NAME}" \
       -t subscriptions -t invoices -t payment_ledgers -t workspace_entitlements \
       -F c -b -f "${TARGET_DIR}/hyrrapp_billing_pre_migration.dump"
     ```
3. **Point-in-Time Recovery (PITR) & WAL Archiving**:
   - On managed cloud environments (AWS RDS / GCP Cloud SQL / CrunchyData PGO), continuous WAL archiving is enabled with 5-minute archive timeouts (`archive_timeout = 300`), enabling rollback to any millisecond within the previous 7 days.

### 2.2 Resumes & Document Storage Backups
* **Storage Location**: Container volume `/app/data/storage` (`UserDocument` records, verification evidence).
* **Backup Method**: Synchronized compressed tarball (`documents.tar.gz` / `documents.zip`) matching the exact timestamp of the database snapshot.
* **Integrity Guarantee**: Each file's SHA-256 is reconciled against the database column `user_documents.file_checksum`.

### 2.3 Application Configuration & Kubernetes State
* **GitOps Alignment**: Application code, Dockerfiles, and Kubernetes manifests are backed up through version control in Git.
* **ConfigMap & Secret Templates**: Stored in `deploy/k8s/` and populated via secure environment injection in CI/CD pipelines.

---

## 3. Cryptographic Manifest & Integrity Verification

Every backup run must generate an immutable `manifest.json` signed with a SHA-256 digest:

```json
{
  "backupId": "backup-20261025_020000",
  "createdAt": "2026-10-25T02:00:00Z",
  "environment": "production",
  "gitCommit": "8f3b1a2",
  "schemaVersion": "V74_1",
  "artifacts": [
    {
      "fileName": "hyrrapp_db.dump",
      "component": "DATABASE",
      "strategy": "FULL",
      "sizeBytes": 48291040,
      "sha256Checksum": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
      "encryption": "AES_256_GCM",
      "createdAt": "2026-10-25T02:05:12Z"
    },
    {
      "fileName": "documents.tar.gz",
      "component": "DOCUMENTS",
      "strategy": "FULL",
      "sizeBytes": 128490120,
      "sha256Checksum": "ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb",
      "encryption": "AES_256_GCM",
      "createdAt": "2026-10-25T02:08:45Z"
    }
  ],
  "manifestSha256": "4b227777d4dd1fc61c6f884f48641d02b4d121d3fd328cb08b5531fcacdabf8a"
}
```

---

## 4. Encryption & Security Standards

1. **Encryption at Rest**:
   - All backup dump files and archives must be encrypted using AES-256-GCM before transfer to off-site object storage.
   - Backup encryption keys are managed in Cloud KMS or HashiCorp Vault and never stored within the backup directory.
2. **Access Control & Least Privilege**:
   - Backup operator service accounts (`hirrapp-backend-sa`) possess read-only database privileges for logical dumps and write-only permissions on the backup bucket.
   - Deletion permissions on backup buckets are strictly forbidden for application service accounts (Object Lock / WORM immutability enabled for 30 days).

---

## 5. Retention & Expiration Lifecycle (GFS)

HirrApp applies the Grandfather-Father-Son (GFS) retention schedule via [RetentionPolicyService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/recovery/RetentionPolicyService.java):

| Tier | Retention Period | Frequency | Pruning Safety Rule |
|---|---|---|---|
| **Daily (Son)** | 7 Days | Generated every 24 hours | Keep newest 7; prune older daily backups automatically |
| **Weekly (Father)** | 4 Weeks | Preserved every Sunday at 02:00 UTC | Archived to cold storage tier |
| **Monthly (Grandfather)** | 12 Months | Preserved on 1st of each month | Immutable WORM retention |
| **Annual Compliance** | 7 Years | Preserved on Dec 31st | Required for financial, billing, and tax audits |

* **Pruning Safeguard**: Pruning scripts validate the destination directory to ensure no path traversal (`..`), verify that non-backup files are preserved, and support `--dry-run` inspection.
