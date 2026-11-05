# Module 12 — Data Retention, Expiration, Privacy & Safe Deletion

## 1. Architectural Separation: Expiration vs. Retention Deletion

A core requirement of Module 12 is strictly distinguishing **notification expiration** from **retention purge (physical deletion)**:

| Operation | Lifecycle Target | Action Taken | Row Deleted? | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| **Expiration Sweep** (`expireOverdueNotifications`) | Active, non-terminal notifications (`ACCEPTED`, `PENDING`, `PROCESSING`) where `expires_at < referenceTime` | Transitions `lifecycle_status` to `EXPIRED` via [`NotificationLifecycleManager`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationLifecycleManager.java) | **No** (row is preserved for audit and troubleshooting) | Prevents stale time-sensitive notifications (e.g., interview reminders after the meeting has passed) from being dispatched late |
| **Retention Purge** (`purgeRetainedData`) | Terminal notifications (`COMPLETED`, `FAILED`, `CANCELLED`, `EXPIRED`) and `notification_delivery_records` older than policy cutoffs | Deletes aged terminal rows in bounded batches using `deleteAllInBatch` | **Yes** (only when `dryRun == false`) | Enforces storage hygiene and data minimization compliance after audit retention windows elapse |

Active notifications (`ACCEPTED`, `PENDING`, `PROCESSING`) are **never** eligible for retention purge, regardless of age, until they transition to a terminal state.

---

## 2. Configurable Retention Policies

Configured via [`NotificationRetentionProperties`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/config/NotificationRetentionProperties.java) (`hyrrapp.notification.retention.*` in [`application.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/resources/application.yaml)):

| Property | Environment Variable | Default | Description |
| :--- | :--- | :--- | :--- |
| `completed-notification-retention-days` | `HIRR_NOTIFICATION_RETENTION_COMPLETED_DAYS` | `90` days | Retention period for `COMPLETED` notifications |
| `failed-and-expired-retention-days` | `HIRR_NOTIFICATION_RETENTION_FAILED_DAYS` | `30` days | Retention period for `FAILED`, `CANCELLED`, and `EXPIRED` notifications |
| `delivery-record-retention-days` | `HIRR_NOTIFICATION_RETENTION_DELIVERY_DAYS` | `60` days | Retention period for `notification_delivery_records` channel logs |
| `cleanup-batch-size` | `HIRR_NOTIFICATION_RETENTION_BATCH_SIZE` | `100` rows | Maximum records processed per sweep to prevent long database locks |
| `dry-run-default` | `HIRR_NOTIFICATION_RETENTION_DRY_RUN` | `false` | Default dry-run flag for scheduled or manual retention invocations |

---

## 3. Dry-Run Inspection & Bounded-Batch Execution

[`NotificationRetentionAndPrivacyService.purgeRetainedData(referenceTime, batchSize, dryRun)`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationRetentionAndPrivacyService.java):
1. Queries eligible rows using `PageRequest.of(0, boundedBatch)` ordered by oldest `updated_at` / `created_at` first, backed by `idx_notifications_retention_cleanup` and `idx_deliv_rec_created`.
2. When `dryRun == true`, returns a `RetentionCleanupResult` containing exact counts of eligible `COMPLETED`, `FAILED`/`CANCELLED`/`EXPIRED`, and `NotificationDeliveryRecord` rows **without executing any `DELETE` statement**.
3. When `dryRun == false`, executes `deleteAllInBatch` only on the bounded batch and logs structured operational counts without exposing recipient PII.

---

## 4. Data Privacy, Minimization & PII Redaction

- **No Sensitive Credentials in Payloads**: Notification entities store only recruitment workflow context (`title`, `message`, `relatedResourceType`, `relatedResourceId`) and never persist passwords, raw JWTs, or secret tokens.
- **PII Email Masking (`maskEmailForDiagnostics`)**: Converts email addresses such as `alice.smith@hyrrapp.com` into `a***h@hyrrapp.com` (or `[redacted]` when null/blank) for diagnostic logs and privacy-scrubbed audit records.
- **In-Place PII Anonymization (`anonymizeNotificationPii`)**: Allows redacting `user_email` on retained terminal notifications while preserving non-PII operational telemetry (`id`, `tenant_id`, `type`, `channel`, `lifecycle_status`, `created_at`).

