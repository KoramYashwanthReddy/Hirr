# Module 12 — Schema Migrations, Indexing & Data Integrity

## 1. Version-Controlled Schema Migration Strategy

`hyrrapp-notification-service` maintains deterministic, forward-compatible SQL migration scripts under `services/hyrrapp-notification-service/src/main/resources/db/migration/` alongside the consolidated bootstrap [`schema.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/resources/schema.sql):

1. [`V1__notification_service_baseline_schema.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/resources/db/migration/V1__notification_service_baseline_schema.sql):
   - Establishes the baseline tables (`notification_events`, `webhook_deliveries`, `notification_consumer_inbox`, `notifications`, `notification_preferences`, `notification_delivery_records`) and baseline single-column/unique constraints.
2. [`V2__notification_data_integrity_and_retention_indexes.sql`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/resources/db/migration/V2__notification_data_integrity_and_retention_indexes.sql):
   - Adds composite indexes required for Module 12 tenant-isolated queries, expiration sweeps, bounded-batch retention cleanup, and delivery record idempotency correlation.
   - Uses `CREATE INDEX IF NOT EXISTS` to remain non-destructive and safely repeatable across both PostgreSQL and H2 (`MODE=PostgreSQL`).

---

## 2. Schema Constraints & Column Integrity

### 2.1 `notifications` Table
- **Primary Key**: `id BIGSERIAL PRIMARY KEY`
- **Mandatory Not-Null Columns**:
  - `user_id BIGINT NOT NULL`
  - `type VARCHAR(50) NOT NULL`
  - `channel VARCHAR(50) NOT NULL DEFAULT 'IN_APP'`
  - `lifecycle_status VARCHAR(30) NOT NULL DEFAULT 'ACCEPTED'`
  - `title VARCHAR(200) NOT NULL`
  - `message VARCHAR(2000) NOT NULL`
  - `status VARCHAR(20) NOT NULL DEFAULT 'UNREAD'`
  - `created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
  - `updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP`
  - `version BIGINT NOT NULL DEFAULT 0`
- **Unique Constraints**:
  - `idempotency_key VARCHAR(255) UNIQUE` (`uk_notifications_idempotency`) — prevents duplicate notification persistence under concurrent retries or redelivered domain events.
- **Optimistic Concurrency Control**:
  - `@Version` on `Notification.version` (`BIGINT NOT NULL DEFAULT 0`) ensures concurrent state transitions or read-status updates detect stale writes and throw `ObjectOptimisticLockingFailureException`.

### 2.2 `notification_preferences` Table
- **Unique Constraint**: `user_id BIGINT NOT NULL UNIQUE` (`idx_notification_pref_user_id`) — guarantees at most one preference row per user.

### 2.3 `notification_consumer_inbox` Table
- **Unique Constraint**: `CONSTRAINT uk_notif_inbox_event_consumer UNIQUE (event_id, consumer_name)` — enforces idempotent event consumption per consumer group.

---

## 3. Index Design & Query Access Path Alignment

| Index Name | Table | Columns | Query Pattern Supported |
| :--- | :--- | :--- | :--- |
| `idx_notifications_tenant_user_created` | `notifications` | `(tenant_id, user_id, created_at)` | Tenant-scoped user inbox pagination (`findTenantSafeByUserId`) |
| `idx_notifications_user_status_created` | `notifications` | `(user_id, status, created_at)` | Unread notification listing and unread badge count (`findTenantSafeByUserIdAndStatus`) |
| `idx_notifications_lifecycle_expires` | `notifications` | `(lifecycle_status, expires_at)` | Bounded-batch expiration sweep (`findExpiredActiveNotifications`) |
| `idx_notifications_retention_cleanup` | `notifications` | `(lifecycle_status, updated_at)` | Bounded-batch retention purge of terminal records (`findNotificationsEligibleForRetentionPurge`) |
| `uk_notifications_idempotency` | `notifications` | `(idempotency_key)` UNIQUE | Idempotent command & event deduplication (`findByIdempotencyKey`) |
| `idx_deliv_rec_idempotency` | `notification_delivery_records` | `(idempotency_key)` | Channel delivery deduplication lookup |
| `idx_deliv_rec_notification_id` | `notification_delivery_records` | `(notification_id)` | Correlating channel delivery attempts to parent notification |
| `idx_deliv_rec_created` | `notification_delivery_records` | `(created_at)` | Bounded-batch retention purge of aged delivery audit records |

---

## 4. Rollback & Forward-Fix Considerations

- **Additive Evolution**: `V2__notification_data_integrity_and_retention_indexes.sql` only adds secondary indexes and never drops or renames columns or tables, allowing zero-downtime rollback of application binaries to Module 11 without schema incompatibility.
- **Forward-Fix Remediation**: If an index requires adjustment in future modules, a new `V3__*.sql` migration script must be added rather than mutating historical migration files.

