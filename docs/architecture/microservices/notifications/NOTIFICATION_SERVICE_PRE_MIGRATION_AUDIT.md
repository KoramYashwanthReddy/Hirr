# MODULE 36 — PRE-MIGRATION AUDIT: NOTIFICATION SERVICE & DELIVERY AUTOMATION

**Status:** Completed  
**Service Target:** `services/hyrrapp-notification-service` (Port 8082)  
**Author:** Senior Java Microservices Architect & Enterprise Notification Specialist  
**Date:** October 2026  

---

## 1. Executive Summary

HirrApp's notification capabilities were previously split across:
1. The monolithic core under `com.hyrrapp.modules.notification` and `com.hyrrapp.modules.email`, which implemented rich in-app notification tracking, unread counts, mark-all-as-read operations, user notification preference gating, email dispatch with HTML templates, and event consumers.
2. A lightweight notification service skeleton created in Module 24 (`services/hyrrapp-notification-service`), which implemented internal webhook and notification event dispatching (`NotificationEvent` and `WebhookDeliveryRecord`) on port 8082.

Module 36 completes the migration of HirrApp's full notification domain into `services/hyrrapp-notification-service`, establishing an independent single-writer boundary with:
* In-app notifications with pagination, sorting, read status tracking, unread badges, and deletion/dismissal.
* User-configurable multi-channel notification preferences (application, interview, calendar, verification, general, email, and in-app channels).
* Email notification dispatch with HTML escaping, template parameterization, retry backoff, and non-blocking test simulation (safe against real SMTP calls).
* Real-time notification dispatch via WebSocket/STOMP.
* Event-driven notification generation from domain events and Kafka messages with inbox idempotency deduplication.
* Administrative delivery monitoring and retry diagnostics.
* Reversible API Gateway routing and cutover management.
* Strict database isolation with zero connection to PostgreSQL port 5432.

---

## 2. Existing Monolith Notification Inventory

### 2.1 Entities & Repositories
* `com.hyrrapp.modules.notification.entity.Notification`:
  - Fields: `id`, `user` (monolith JPA relation), `type` (`NotificationType`), `title`, `message`, `status` (`NotificationStatus`: `UNREAD`, `READ`), `relatedResourceType` (`RelatedResourceType`), `relatedResourceId`, `idempotencyKey` (unique), `createdAt`, `readAt`, `updatedAt`.
  - Database table: `notifications` with indexes on `user_id`, `(user_id, created_at)`, `(user_id, status, created_at)`, and unique index on `idempotency_key`.
* `com.hyrrapp.modules.notification.entity.NotificationPreference`:
  - User-configurable preference toggles: `enabled`, `applicationNotificationsEnabled`, `applicationStatusNotificationsEnabled`, `interviewNotificationsEnabled`, `interviewReminderNotificationsEnabled`, `generalNotificationsEnabled`, `emailNotificationsEnabled`, `inAppNotificationsEnabled`, `verificationNotificationsEnabled`, `deadlineReminderNotificationsEnabled`, `calendarEventNotificationsEnabled`, `calendarReminderNotificationsEnabled`, `calendarReminderLeadTimeMinutes`.
  - Database table: `notification_preferences` with unique index on `user_id`.
* `com.hyrrapp.modules.email.entity.EmailMessage`:
  - Tracks outgoing emails, recipient email, subject, body, status (`QUEUED`, `SENT`, `FAILED`), attempt count, provider message ID, and failure reasons.

### 2.2 Controllers & Endpoints
* `NotificationController`:
  - Base paths: `/api/notifications`, `/api/v1/notifications`
  - `GET /`: Paginated list of notifications for authenticated user
  - `GET /unread`: Paginated list of unread notifications
  - `GET /unread-count`: Returns `{ count: N }`
  - `GET /{id}`: Fetch single notification (with user ownership validation)
  - `PATCH` & `POST /{id}/read`: Mark notification as read
  - `PATCH` & `POST /read-all`: Mark all notifications as read
  - `POST` & `DELETE /{id}/dismiss`: Dismiss/delete notification
  - `DELETE /{id}`: Delete notification
  - `GET /preferences`: Get preferences
  - `PUT /preferences`: Update preferences
* `NotificationPreferenceController`:
  - Base paths: `/api/notification-preferences`, `/api/v1/notification-preferences`
  - `GET /` and `PUT /`
* `AdminNotificationDeliveryController`:
  - Base paths: `/api/admin/notification-deliveries`, `/api/v1/admin/notification-deliveries`
  - `GET /`: Paginated email and delivery logs (ADMIN only)
  - `GET /stats`: Aggregated delivery status metrics
  - `GET /{id}`: Single delivery inspection

### 2.3 Event Consumers & Schedulers
* `NotificationEventConsumer`: Consumes internal Spring domain events (`APPLICATION_CREATED`, `APPLICATION_STATUS_CHANGED`, `INTERVIEW_CREATED`, `INTERVIEW_RESCHEDULED`, `INTERVIEW_CANCELLED`, `INTERVIEW_REMINDER`, `CALENDAR_EVENT_*`, `COMPANY_APPROVED`, `COMPANY_SUSPENDED`).
* `NotificationKafkaConsumer`: Consumes Kafka events on topic `hyrrapp.notification.event.v1` with manual acknowledgment and inbox deduplication.

---

## 3. Existing Notification Microservice Inventory (`hyrrapp-notification-service`)

### 3.1 Components in `services/hyrrapp-notification-service`
* `NotificationEvent`: Entity with `recipientEmail`, `userId`, `tenantId`, `title`, `message`, `channel` (`EMAIL`, `IN_APP`, `WEBSOCKET`, `WEBHOOK`), `status` (`PENDING`, `DELIVERED`, `FAILED`, `READ`).
* `WebhookDeliveryRecord`: Entity with `tenantId`, `destinationUrl`, `eventType`, `payload`, `status`, `attempts`, `lastAttemptAt`.
* `NotificationDeliveryService`: Dispatches internal notifications and webhooks.
* `InternalNotificationController`: Endpoints `/internal/notifications/dispatch` and `/internal/notifications/webhook`.
* `NotificationController`: Basic prototype query `/api/v1/notifications?email=...` and `/api/v1/notifications/{id}/read`.
* `NotificationSecurityConfiguration`: Configured with `InternalServiceSecurityFilter`.

### 3.2 Gaps Identified for Full Module 36 Migration
1. **Domain Boundary Decoupling:** In monolith, `Notification` and `NotificationPreference` had direct `@ManyToOne` / `@OneToOne` relations to `com.hyrrapp.modules.auth.entity.User`. In the microservice, this must use scalar `Long userId` mapped to column `user_id` to prevent cross-service database coupling.
2. **Missing In-App Notification Entities & Repositories:** Need full `Notification` entity, `NotificationPreference` entity, and `NotificationDeliveryRecord` in `com.hyrrapp.notification.entity`.
3. **Missing DTOs and Contracts:** `NotificationResponse`, `NotificationPreferenceResponse`, `UnreadNotificationCountResponse`, `UpdateNotificationPreferenceRequest`, `CreateNotificationCommand`.
4. **Missing Full API Surface:**
   - In-app notification endpoints (`/api/notifications/**`, `/api/v1/notifications/**`) with pagination, sorting, unread count, mark-all-as-read, dismiss/delete.
   - Preference endpoints (`/api/notification-preferences/**`, `/api/v1/notification-preferences/**`).
   - Admin delivery monitoring endpoints (`/api/admin/notification-deliveries/**`, `/api/v1/admin/notification-deliveries/**`).
5. **Security & Authentication:** Needs standalone JWT verification (`NotificationJwtTokenProvider`, `NotificationJwtAuthenticationFilter`, `NotificationPrincipal`) without importing monolithic auth classes.
6. **Multi-Channel Delivery Support:**
   - In-app persistence.
   - Email delivery with safe HTML escaping, template variable substitution, retry with exponential backoff, and mock simulation in non-prod/test environments.
   - Real-time WebSocket / STOMP dispatch for connected clients.
7. **Event Consumer & Scheduled Reminders:** Ingestion of domain and Kafka events into notifications with inbox idempotency.
8. **Gateway Cutover Configuration:** Update `hyrrapp-gateway` with `cutoverNotification` flag and route definitions.

---

## 4. Frontend Integration Analysis

The frontend contains 4 primary notification integrations:
* `src/main/resources/static/app/user/notifications/notifications.api.js`
* `src/main/resources/static/app/company-owner/layout/notifications/notifications.api.js`
* `src/main/resources/static/app/interviewer/notifications/notifications.api.js`
* `src/main/resources/static/app/recruiter/notifications/notifications.api.js`

All 4 integrations call standard endpoints:
* `GET /api/notifications`
* `GET /api/notifications/unread`
* `GET /api/notifications/unread-count`
* `PATCH /api/notifications/{id}/read`
* `PATCH /api/notifications/read-all`
* `DELETE /api/notifications/{id}`
* `GET /api/notifications/preferences`
* `PUT /api/notifications/preferences`

The migrated `hyrrapp-notification-service` must support all of these paths identically, preserving 100% frontend compatibility.

---

## 5. Migration Plan

* **Step 1:** Enhance `services/hyrrapp-notification-service/pom.xml` with dependencies for WebSocket, Security, Mail, and JWT.
* **Step 2:** Define domain model with scalar `userId`:
  - `Notification`, `NotificationPreference`, `NotificationDeliveryRecord`, enums (`NotificationType`, `NotificationStatus`, `RelatedResourceType`, `NotificationChannel`).
* **Step 3:** Implement Spring Data JPA repositories with optimized queries (`findByUserId`, `countByUserIdAndStatus`, `markAllAsReadByUserId`).
* **Step 4:** Implement security infrastructure:
  - `NotificationPrincipal`, `NotificationJwtTokenProvider`, `NotificationJwtAuthenticationFilter`, `InternalNotificationAuthFilter`.
* **Step 5:** Implement multi-channel delivery services:
  - `NotificationService`: in-app persistence, preference gating, unread counting, read marking.
  - `EmailNotificationService`: template resolution, HTML sanitization, bounded retries, test simulation.
  - `RealtimeNotificationService`: WebSocket STOMP broadcast to `/user/queue/notifications` and `/topic/notifications`.
* **Step 6:** Implement REST controllers:
  - `NotificationController` (`/api/notifications`, `/api/v1/notifications`).
  - `NotificationPreferenceController` (`/api/notification-preferences`, `/api/v1/notification-preferences`).
  - `AdminNotificationDeliveryController` (`/api/admin/notification-deliveries`, `/api/v1/admin/notification-deliveries`).
  - `InternalNotificationController` (`/internal/notifications/dispatch`, `/internal/v1/notifications/dispatch`).
* **Step 7:** Implement event ingestion and scheduled reminder tasks:
  - `NotificationDomainEventConsumer` with inbox idempotency.
  - `NotificationReminderScheduler` with deduplicated reminder checks.
* **Step 8:** Configure API Gateway routing and cutover flag in `services/hyrrapp-gateway`.
* **Step 9:** Comprehensive test suite in `services/hyrrapp-notification-service/src/test/java/com/hyrrapp/notification/` (100% isolated H2, zero port 5432).
