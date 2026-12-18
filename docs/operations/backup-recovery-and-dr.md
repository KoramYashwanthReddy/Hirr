# Backup, Recovery, Rollback & Disaster Recovery

## Backup & Restore Scripts (`scripts/backup/`, `scripts/recovery/`)

- **Full Backup:** `scripts/backup/backup-all.ps1` and `scripts/backup/backup-all.sh`.
- **Notification DB Backup & Restore:** `scripts/recovery/backup-notification-database.ps1` and `scripts/recovery/restore-notification-database.ps1`.
- **Core Database Restore & Integrity:** `scripts/recovery/restore-database.ps1` and `scripts/recovery/verify-integrity.ps1`.
- **Kubernetes Scheduled Backup:** `deploy/k8s/11-backup-cronjob.yaml`.

## Rollback & Recovery Procedures

1. **Application Rollback:** Re-deploy the previous immutable container image tag in Kubernetes (`04-backend-deployment.yaml` / `04-frontend-deployment.yaml`) or Compose.
2. **Database Migration Rollback:** Flyway migrations (especially destructive drops like `V1_53` / `V1_55`) are forward-only; restore from a pre-migration snapshot using `scripts/recovery/restore-database.ps1` and verify with `scripts/recovery/verify-integrity.ps1`.
3. **Verification Status:** Live production PITR drills and RPO/RTO timings have **not** been executed in this repository checkout (`UNVERIFIED`).
