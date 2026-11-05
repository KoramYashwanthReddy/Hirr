# Notification & Email Data and Entity Ownership Matrix

**Document Reference:** `HIRR-NOTIF-MOD-02-DATA`  
**Module Identifier:** `Module 02` (Fixed 50-Module Roadmap)  
**Target Ecosystem:** Relational Tables, JPA Entities, Caching Layers & Transactional Outbox  
**Author:** Database Reliability Engineer & Data Architecture Specialist  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 02  

---

## 1. Relational Entity Ownership & Access Patterns

This matrix governs all persistent database entities and tables relevant to the notification ecosystem.

| Table Name | JPA Entity Class | Current Readers | Current Writers | Authoritative Target Owner | Cross-Service Access Pattern | Migration Action Required |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `notifications` | `com.hyrrapp.notification.entity.Notification` | Monolith & Microservice | Monolith (in-process) & Microservice | **`hyrrapp-notification-service`** | REST API (`/api/notifications`) or SSE Stream | Decommission monolith writes; ingest via Kafka events |
| `notification_preferences` | `com.hyrrapp.notification.entity.NotificationPreference` | Monolith & Microservice | Monolith & Microservice | **`hyrrapp-notification-service`** | REST API (`/api/notification-preferences`) | Reconcile user quiet hours preferences to microservice DB |
| `notification_delivery_records` | `com.hyrrapp.notification.entity.NotificationDeliveryRecord` | Microservice Only | Microservice Only | **`hyrrapp-notification-service`** | Internal Admin REST API | Already isolated in microservice |
| `notification_inbox_events` | `com.hyrrapp.notification.entity.NotificationInboxEvent` | Microservice Only | Microservice Consumer | **`hyrrapp-notification-service`** | Internal (Idempotency Deduplication) | Already isolated in microservice |
| `notification_outbox_events` | `com.hyrrapp.notification.entity.NotificationOutboxEvent` | Microservice Dispatcher | Microservice Domain | **`hyrrapp-notification-service`** | Asynchronous Kafka Broker Poller | Already isolated in microservice |
| `email_studio_templates` | `com.hyrrapp.notification.entity.EmailStudioTemplate` | Microservice Studio | Super-Admin UI | **`hyrrapp-notification-service`** | Admin REST API | Migrate legacy HTML templates to Studio format |
| `email_studio_template_versions` | `com.hyrrapp.notification.entity.EmailStudioTemplateVersion` | Microservice Renderer | Super-Admin UI | **`hyrrapp-notification-service`** | Admin REST API | Versioned immutable storage |
| `email_recipient_suppressions` | `com.hyrrapp.notification.entity.EmailRecipientSuppression` | Microservice Delivery | Webhook Controller | **`hyrrapp-notification-service`** | Internal Pre-Dispatch Check | Already isolated in microservice |
| `browser_push_subscriptions` | `com.hyrrapp.notification.entity.BrowserPushSubscription` | Microservice Push | User Browser UI | **`hyrrapp-notification-service`** | REST API (`/api/notifications/push/subscribe`)| Already isolated in microservice |
| `calendar_reminders` | `com.hyrrapp.modules.calendar.entity.CalendarReminder` | Calendar Module | Calendar Scheduler | **`hyrrapp-interview-service`** | Event (`InterviewReminderDueEvent`) | Decouple from User entity; resolve FK teardown defect |
| `users` | `com.hyrrapp.modules.auth.entity.User` | Entire Monolith | Identity Controller | **`hyrrapp-identity-service`** | Stateless JWT Claims (`sub`, `email`, `roles`) | Microservice uses scalar `Long userId`, zero FKs |

---

## 2. Foreign Key Decoupling & Scalar References

### 2.1 The Monolith Relational Anti-Pattern
In the monolithic database, foreign keys link `notifications` directly to `users`:
```sql
-- Monolith Schema
ALTER TABLE notifications ADD CONSTRAINT fk_notifications_user 
FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
```
*Consequence:* Testing or dropping user records creates cascading database locks and blocks independent database partitioning.

### 2.2 Microservice Bounded Context Model
The autonomous notification microservice eliminates relational foreign keys entirely:
```sql
-- services/hyrrapp-notification-service/src/main/resources/schema.sql
CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id BIGINT,
    user_id BIGINT NOT NULL,
    user_email VARCHAR(255),
    title VARCHAR(200) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
);
CREATE INDEX idx_notifications_user_id ON notifications (user_id);
```
*Architectural Guarantee:* The notification database operates with 100% independence. A failure or maintenance event in the identity database has zero impact on notification queries.
