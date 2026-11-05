# Report Management & Retention Policies — HUSP Module 74

## 1. Report Lifecycle & Metadata

Reports are tracked in PostgreSQL (`search_reports`) as durable, audit-proof references:

- **`reportId`**: Secure random identifier (`rpt_{uuid16}`).
- **`jobId`**: Source export execution job.
- **`userId` & `tenantId`**: Strict tenant isolation boundaries.
- **`fileStoragePath`**: Relative path within the private report directory.
- **`fileSizeBytes` & `fileSha256`**: Exact file integrity metadata.
- **`downloadCount` & `lastDownloadedAt`**: Access telemetry for compliance and audit reporting.
- **`createdAt` & `expiresAt`**: Retention lifecycle boundaries.
- **`deletedAt`**: Soft-deletion timestamp.

---

## 2. Retention Policy & Automated Pruning

1. **Default Retention Window**:
   - Reports expire after **30 days** by default (`expiresAt = createdAt + 30 days`).
2. **Scheduled Pruning Job**:
   - A Spring `@Scheduled(cron = "0 0 2 * * ?")` sweep runs daily at 2:00 AM.
   - It queries all active reports where `expiresAt < now()` and `deletedAt IS NULL`.
   - The underlying physical files on disk are unlinked and purged.
   - The database records are marked with `deletedAt = now()`.
   - Expired reports can no longer be downloaded via the API.

