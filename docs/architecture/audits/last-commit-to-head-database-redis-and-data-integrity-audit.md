# Report 7 — Database, Redis, and Data Integrity Audit

**Document ID:** HIRR-AUDIT-NOTIF-07  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Relational Schemas, Monolith Foreign Key Defect, Redis Caching & Isolation  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** Database Reliability Engineer & Principal Data Architect  

---

## 1. Microservice Relational Schema (`schema.sql`)

The notification microservice schema is fully defined in `services/hyrrapp-notification-service/src/main/resources/schema.sql` (23,386 bytes) and tested against both H2 (PostgreSQL compatibility mode) and PostgreSQL 15+.

### 1.1 Core Tables and Indexing

| Table Name | Primary Key | Key Foreign Keys / Scalar Refs | Indexes | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `notifications` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `user_id BIGINT`, `tenant_id VARCHAR` | `idx_notif_user_unread (user_id, is_read)`, `idx_notif_created (created_at)` | Core notification records |
| `notification_preferences` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `user_id BIGINT UNIQUE` | `idx_notif_pref_user (user_id)` | User quiet hours and channel preferences |
| `notification_delivery_records` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `notification_id BIGINT` | `idx_deliv_notif (notification_id)`, `idx_deliv_status (status)` | Delivery attempts, timestamps, and error codes |
| `notification_inbox_events` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `event_id VARCHAR UNIQUE` | `idx_inbox_event_id (event_id)` | Idempotency deduplication table |
| `notification_outbox_events` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `aggregate_id VARCHAR` | `idx_outbox_status (status, created_at)` | Transactional outbox for event publication |
| `email_studio_templates` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `template_key VARCHAR UNIQUE` | `idx_template_key (template_key)` | Email template descriptors |
| `email_studio_template_versions` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `template_id BIGINT` | `idx_tpl_ver_lookup (template_id, version)` | Immutable template versions |
| `email_recipient_suppressions` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `email VARCHAR UNIQUE` | `idx_suppression_email (email)` | Suppression list for bounces and unsubscribes |
| `browser_push_subscriptions` | `id BIGINT GENERATED ALWAYS AS IDENTITY` | `user_id BIGINT`, `endpoint VARCHAR(1024)` | `idx_push_sub_user (user_id)` | Web push subscription endpoints |

---

## 2. Monolith Foreign Key Defect Analysis (Category C)

### 2.1 Failure Symptom
During execution of `mvnw.cmd test -Dtest=*Notification*Test` on the monolith, 21 test failures and errors were recorded, 6 of which in `NotificationDeliveryWorkflowIntegrationTest` failed with:
```
org.springframework.dao.DataIntegrityViolationException: could not execute statement [
  Referential integrity constraint violation: "FKKGNX00MGF9LPNDPYM53FB7L7J: 
  PUBLIC.CALENDAR_REMINDERS FOREIGN KEY(USER_ID) REFERENCES PUBLIC.USERS(ID)"
]
```

### 2.2 Forensic Root Cause
1. **Coupling in Monolith:** The monolithic database schema defines a foreign key constraint:
   `CONSTRAINT FKKGNX00MGF9LPNDPYM53FB7L7J FOREIGN KEY (USER_ID) REFERENCES USERS(ID)` on `CALENDAR_REMINDERS`.
2. **Setup Assumptions:** In `NotificationDeliveryWorkflowIntegrationTest.java`, the `@BeforeEach` method invokes:
   ```java
   @BeforeEach
   void setUp() {
       notificationRepository.deleteAll();
       userRepository.deleteAll(); // <--- TRIGGERS FK VIOLATION
   }
   ```
3. **Residual Test State:** Previous calendar module tests (`CalendarNotificationAndReminderIntegrationTest`) populated `CALENDAR_REMINDERS` with rows pointing to user records. When `userRepository.deleteAll()` is executed, the database blocks the deletion because `calendar_reminders` rows still point to those users.
4. **Contrast with Microservice:** The notification microservice in `services/hyrrapp-notification-service` does NOT have a `users` table or foreign key to `CALENDAR_REMINDERS`. It stores only scalar `Long userId`, completely insulating it from cross-module relational cascading issues.

---

## 3. Redis Architecture & Key Namespaces

The notification service utilizes Redis for caching, rate limiting, and ephemeral token management:

| Redis Key Pattern | Data Structure | TTL | Purpose |
| :--- | :--- | :--- | :--- |
| `hyrrapp:notif:stream_ticket:{ticket}` | `STRING` (UserId + TenantId) | 60 seconds | Ephemeral single-use ticket for SSE connection |
| `hyrrapp:notif:unread_count:{userId}` | `STRING` (Integer count) | 300 seconds | Cached unread notification count |
| `hyrrapp:notif:lock:{jobName}` | `STRING` (Worker ID) | 60–300 seconds | Distributed lock for background scheduler tasks |
| `hyrrapp:notif:rate_limit:{userId}` | `STRING` (Counter) | 60 seconds | Sliding window rate limiting on API dispatches |
| `hyrrapp:notif:circuit_breaker:{provider}` | `HASH` (Failure metrics) | 120 seconds | State tracking for provider failover circuit breaker |

### 3.1 Resilience & Cluster Readiness
- Redis operations in `NotificationRedisCacheService` wrap calls in try-catch fallback blocks. If Redis is unavailable or times out, the service falls back to direct database queries without failing user requests.
