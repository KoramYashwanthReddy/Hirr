# Module 12 — Notification Data Architecture & Database Ownership

## 1. Executive Summary

This document defines the authoritative database and persistence architecture for HirrApp's **Notification Data Service** (`services/hyrrapp-notification-service`) established in **Module 12**. It documents how notification tables are isolated from the legacy monolith database, enforces strict single-service write ownership, and prevents cross-service table coupling.

---

## 2. Database Ownership Model & Migration Topology

HirrApp is undergoing a staged migration from a monolithic Spring Boot application to independently deployable microservices. During this transition, two persistence contexts exist in the repository:

1. **Extracted Notification Service Datasource (`services/hyrrapp-notification-service`) — AUTHORITATIVE TARGET**:
   - **Service Owner**: `hyrrapp-notification-service`
   - **Datasource Configuration**: Configured via `HIRR_NOTIFICATION_DB_URL` (`SPRING_DATASOURCE_URL`) in [`application.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/resources/application.yaml).
   - **Host Database Isolation Invariant**: Enforced by [`NotificationServiceArchitectureTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/NotificationServiceArchitectureTest.java), which scans all source and configuration files in `services/hyrrapp-notification-service/src` to guarantee zero references to the shared monolithic PostgreSQL instance on port `5432` and zero imports of monolithic entity/repository packages.
2. **Legacy Monolith Shared Schema (`src/main/resources/schema.sql`) — TRANSITIONAL COMPATIBILITY**:
   - Retains legacy `notifications`, `notification_preferences`, and `email_messages` tables for in-process monolith adapters until cutover is completed.
   - Governed by [`DatabaseOwnershipRegistry`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/persistence/DatabaseOwnershipRegistry.java), which assigns logical domain ownership of `notifications`, `notification_preferences`, and `email_messages` to `hyrrapp-notification`.

---

## 3. Authoritative Table Inventory (`hyrrapp-notification-service`)

All six tables in the Notification Service database are owned exclusively by `hyrrapp-notification-service`. No other microservice is permitted to read or write these tables directly; all cross-service interactions occur via `/internal/notifications/**` REST APIs or canonical `EventEnvelope` messages.

| Table Name | JPA Entity | Primary Purpose | Write Owner | Cross-Service Foreign Keys |
| :--- | :--- | :--- | :--- | :--- |
| `notifications` | [`Notification`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/Notification.java) | Canonical in-app and multi-channel notification records, lifecycle state, tenant scope, and optimistic lock version | `hyrrapp-notification-service` | None (`user_id` and `tenant_id` are logical scalar references) |
| `notification_preferences` | [`NotificationPreference`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/NotificationPreference.java) | Per-user channel and category opt-in/opt-out settings and lead-time configuration | `hyrrapp-notification-service` | None (`user_id` is a logical scalar reference with a `UNIQUE` constraint) |
| `notification_delivery_records` | [`NotificationDeliveryRecord`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/NotificationDeliveryRecord.java) | Channel-level dispatch audit trail (`EMAIL`, `IN_APP`, `WEBSOCKET`, `WEBHOOK`), attempt counts, provider message IDs, and failure diagnostics | `hyrrapp-notification-service` | Logical reference `notification_id` to `notifications(id)` |
| `notification_events` | [`NotificationEvent`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/NotificationEvent.java) | Legacy/operational event delivery log for backward-compatible notification event queries | `hyrrapp-notification-service` | None |
| `webhook_deliveries` | [`WebhookDelivery`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/entity/WebhookDelivery.java) | Outbound tenant webhook dispatch attempts and status tracking | `hyrrapp-notification-service` | None |
| `notification_consumer_inbox` | `notification_consumer_inbox` (SQL table) | Service-owned idempotent event consumer inbox `(event_id, consumer_name)` | `hyrrapp-notification-service` | None |

---

## 4. Decoupling from Monolith Foreign Keys

In the legacy monolith schema (`src/main/resources/schema.sql`), `notifications.user_id` had a physical foreign key `REFERENCES users(id) ON DELETE CASCADE`. In a microservices architecture, physical foreign keys across service databases violate service autonomy and prevent independent database provisioning.

In `hyrrapp-notification-service`:
- `user_id` (`BIGINT NOT NULL`) and `tenant_id` (`BIGINT NULL`) are stored as immutable logical identifiers validated at the API/event boundary via authenticated JWT claims (`NotificationPrincipal`) or trusted internal headers (`InternalTenantContext`).
- Referential integrity within the notification boundary is enforced through application-level transaction boundaries, unique constraints (`uk_notifications_idempotency`, `idx_notification_pref_user_id`, `uk_notif_inbox_event_consumer`), and `@Version` optimistic concurrency control.

