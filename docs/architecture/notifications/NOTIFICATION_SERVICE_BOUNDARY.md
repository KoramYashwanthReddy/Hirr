# NOTIFICATION SERVICE & DELIVERY AUTOMATION BOUNDARY SPECIFICATION

**Service Name:** `hyrrapp-notification-service`  
**Standard Runtime Port:** `8082`  
**Database Schema:** `notification_db`  
**Module:** Module 36  
**Status:** Completed & Verified  

---

## 1. Context & Architectural Mandate

Prior to Module 36, HirrApp's notification logic was scattered across monolithic modules (`com.hyrrapp.modules.notification`, `com.hyrrapp.modules.email`) with tight coupling to `User` entities, synchronous delivery calls, and an early prototype microservice skeleton created in Module 24 (`services/hyrrapp-notification-service`).

Module 36 establishes a unified, independently deployable **Notification and Delivery Automation Microservice** with:
1. Single-writer ownership of the notification domain (`notifications`, `notification_preferences`, `notification_delivery_records`, `notification_events`, `webhook_deliveries`).
2. Complete elimination of cross-service database coupling by referencing external entities strictly via scalar IDs (`userId`, `companyId`, `relatedResourceId`).
3. Multi-channel delivery automation across In-App, Email (SMTP with safe HTML escaping and non-blocking mock simulation), and real-time WebSocket STOMP broadcasting.
4. User-configurable notification preference gating across granular recruitment categories (applications, interviews, calendar, verifications, general notices).
5. Event-driven notification generation with inbox deduplication against duplicate or out-of-order Kafka and domain events.
6. Administrative delivery diagnostics and bounded retry scheduling.
7. Gateway reversible cutover routing.
8. Complete runtime isolation from PostgreSQL port 5432.

---

## 2. Service Domain Ownership & Data Model

### 2.1 Single-Writer Entity Boundary
The service owns its database tables independently:

```
+-----------------------------------------------------------------------------------------+
|                                    notification_db                                      |
+-----------------------------------------------------------------------------------------+
|  notifications                    notification_preferences   notification_delivery_recs  |
|  -------------                    ------------------------   -------------------------- |
|  id (PK)                          id (PK)                    id (PK)                    |
|  user_id (BIGINT, indexed)        user_id (BIGINT, unique)   notification_id (BIGINT)   |
|  user_email (VARCHAR)             enabled (BOOL)             user_id (BIGINT, indexed)  |
|  type (VARCHAR)                   app_notifs_enabled         recipient_email (VARCHAR)  |
|  title (VARCHAR)                  interview_notifs_enabled   channel (VARCHAR)          |
|  message (TEXT)                   general_notifs_enabled     status (VARCHAR, indexed)  |
|  status (VARCHAR: UNREAD/READ)    email_notifs_enabled       subject (VARCHAR)          |
|  related_resource_type            in_app_notifs_enabled      provider_message_id        |
|  related_resource_id              verification_notifs        attempt_count (INT)        |
|  idempotency_key (VARCHAR, unique)calendar_event_notifs      failure_reason (TEXT)      |
|  created_at, read_at, updated_at  created_at, updated_at     idempotency_key (VARCHAR)  |
+-----------------------------------------------------------------------------------------+
```

### 2.2 Decoupling from Monolithic JPA Relationships
* **Monolith State:** `Notification.java` had `@ManyToOne User user` and `NotificationPreference.java` had `@OneToOne User user`.
* **Microservice Boundary:** Replaced with scalar `Long userId` mapped to column `user_id`. The database schema is 100% preserved and backwards-compatible with existing data, while eliminating all JPA compile-time and runtime dependencies on identity tables.

---

## 3. Multi-Channel Delivery Architecture

```
                  +-----------------------------------+
                  |   Incoming Notification Event     |
                  +-----------------+-----------------+
                                    |
                                    v
                     +-----------------------------+
                     |  Inbox Idempotency Check    |
                     +--------------+--------------+
                                    |
                                    v
                     +-----------------------------+
                     | Preference Evaluation Engine|
                     +--------------+--------------+
                                    |
            +-----------------------+-----------------------+
            |                       |                       |
            v                       v                       v
    +---------------+       +---------------+       +---------------+
    | In-App Engine |       | Email Engine  |       | WebSocket STOMP|
    +-------+-------+       +-------+-------+       +-------+-------+
            |                       |                       |
            v                       v                       v
      notifications          JavaMailSender /       /topic/notifications/
          table             Delivery Audit Log          {userId}
```

### 3.1 In-App Notification Engine
* Persisted to `notifications` with `status = UNREAD`.
* Indexed for sub-millisecond retrieval by `(user_id, status, created_at)`.
* Operations: paginated retrieval, unread list, unread counting, `markAsRead`, `markAllAsRead`, and deletion/dismissal.

### 3.2 Email Notification Engine
* Supports SMTP via `JavaMailSender` when enabled in configuration.
* Environment-safe non-blocking simulation when disabled (`hyrrapp.email.enabled=false`), ensuring tests never execute live external SMTP calls.
* Robust HTML escaping on user-controlled inputs (`escapeHtml`) to prevent injection and XSS in email clients.
* Delivery auditing: every email send logs a `NotificationDeliveryRecord` tracking provider ID, attempts, and status.

### 3.3 Real-Time WebSocket STOMP Broadcast
* Connects via `/ws/notifications` with SockJS fallback.
* Broadcasts to `/topic/notifications/{userId}` and `/user/{userId}/queue/notifications`.
* Concurrently dispatches unread badge count updates to `/topic/notifications/{userId}/unread-count`.
* Resilient failure handling: client disconnection never aborts or rolls back the persistent notification transaction.

---

## 4. Preference Evaluation Rules

Before creating or dispatching a notification, `NotificationServiceImpl` evaluates user preferences:
1. **Master Toggle (`enabled`):** If false, all notifications are globally suppressed.
2. **Category Toggle:**
   - `APPLICATION_*` -> `applicationNotificationsEnabled`
   - `APPLICATION_STATUS_CHANGED` -> `applicationStatusNotificationsEnabled`
   - `INTERVIEW_*` -> `interviewNotificationsEnabled`
   - `INTERVIEW_REMINDER` -> `interviewReminderNotificationsEnabled`
   - `CALENDAR_*` -> `calendarEventNotificationsEnabled`
   - `CALENDAR_REMINDER` -> `calendarReminderNotificationsEnabled`
   - `VERIFICATION_*` -> `verificationNotificationsEnabled`
   - `GENERAL`, `NETWORK_*` -> `generalNotificationsEnabled`
3. **Channel Gating:**
   - If `inAppNotificationsEnabled == false` and `emailNotificationsEnabled == true`: dispatches synthetic email notice but suppresses in-app persistence.
   - If `emailNotificationsEnabled == false`: suppresses email dispatch while preserving in-app notification.

---

## 5. Security & Authentication Model

### 5.1 Standalone JWT Validation
* `NotificationJwtTokenProvider`: Decodes identity tokens signed by `hyrrapp-identity-service` without monolith imports.
* `NotificationPrincipal`: Implements `UserDetails`, providing `id`, `email`, `role`, and `companyId`.
* `NotificationJwtAuthenticationFilter`: Extracts JWT bearer tokens and sets `SecurityContext`. Also accepts trusted forwarded gateway headers (`X-User-Id`, `X-User-Email`).

### 5.2 Cross-User Object-Level Authorization
* All query, mark-read, and dismissal operations enforce `findByUserId` and `findByIdAndUserId(id, userId)`.
* User B attempting to view, read, or delete User A's notification receives a `404 Not Found` (via `ResourceNotFoundException`), preventing object enumeration.

### 5.3 Administrative Diagnostics RBAC
* `/api/admin/notification-deliveries/**` endpoints are protected by `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'INTERNAL_SERVICE')")`.
* Candidate or recruiter accounts attempting administrative access receive `403 Forbidden`.

### 5.4 Internal Inter-Service Authentication
* `/internal/notifications/**` endpoints require `X-Internal-Service-Key` matching the configured 32+ character shared secret and an approved `X-Caller-Service`.
* Unauthorized requests without internal keys receive `403 Forbidden`.

---

## 6. Gateway Routing & Cutover Architecture

`services/hyrrapp-gateway` routes notification requests to port `8082`:
* `/api/notifications/**` -> `notification`
* `/api/v1/notifications/**` -> `notification`
* `/api/notification-preferences/**` -> `notification`
* `/api/v1/notification-preferences/**` -> `notification`
* `/api/admin/notification-deliveries/**` -> `notification`
* `/api/v1/admin/notification-deliveries/**` -> `notification`
* `/internal/v1/notifications/**` -> `notification`

Reversible cutover is controlled via `hyrrapp.gateway.cutover-notification: true|false`.
