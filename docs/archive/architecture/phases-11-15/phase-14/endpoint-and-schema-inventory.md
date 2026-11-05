# Module 14 — Notification Endpoint & Schema Inventory

## 1. Complete Endpoint Inventory (`hyrrapp-notification-service`)

### 1.1 User Notification Inbox Endpoints (`NotificationController`)

| Canonical v1 Path | Legacy / Alias Path | HTTP Method(s) | Auth Requirement | Request Parameters / Body | Response Schema |
|---|---|---|---|---|---|
| `/api/v1/notifications` | `/api/notifications` | `GET` | `Bearer JWT` (or legacy `?email=`) | `page` (default `0`), `size` (default `10`, max `50`), `sortDirection` (`asc`/`desc`) | `ApiResponse<PageResponse<NotificationResponse>>` |
| `/api/v1/notifications/unread` | `/api/notifications/unread` | `GET` | `Bearer JWT` | `page` (default `0`), `size` (default `10`, max `50`), `sortDirection` (`asc`/`desc`) | `ApiResponse<PageResponse<NotificationResponse>>` |
| `/api/v1/notifications/unread-count` | `/api/notifications/unread-count` | `GET` | `Bearer JWT` | None | `ApiResponse<UnreadNotificationCountResponse>` |
| `/api/v1/notifications/{id}` | `/api/notifications/{id}` | `GET` | `Bearer JWT` (Owner + Tenant) | Path: `id` (`Long`) | `ApiResponse<NotificationResponse>` |
| `/api/v1/notifications/{id}/read` | `/api/notifications/{id}/read` | `PATCH`, `POST`, `PUT` | `Bearer JWT` (Owner + Tenant) | Path: `id` (`Long`) | `ApiResponse<NotificationResponse>` |
| `/api/v1/notifications/read-all` | `/api/notifications/read-all` | `PATCH`, `POST` | `Bearer JWT` | None | `ApiResponse<Map<String, Object>>` (`{"markedCount": N}`) |
| `/api/v1/notifications/{id}/dismiss` | `/api/notifications/{id}/dismiss` | `POST`, `DELETE` | `Bearer JWT` (Owner + Tenant) | Path: `id` (`Long`) | `ApiResponse<Void>` |
| `/api/v1/notifications/{id}` | `/api/notifications/{id}` | `DELETE` | `Bearer JWT` (Owner + Tenant) | Path: `id` (`Long`) | `ApiResponse<Void>` |

### 1.2 User Notification Preference Endpoints (`NotificationPreferenceController` & `NotificationController`)

| Canonical v1 Path | Legacy / Alias Path(s) | HTTP Method(s) | Auth Requirement | Request Body | Response Schema |
|---|---|---|---|---|---|
| `/api/v1/notification-preferences` | `/api/notification-preferences`, `/api/notifications/preferences`, `/api/v1/notifications/preferences` | `GET` | `Bearer JWT` | None | `ApiResponse<NotificationPreferenceResponse>` |
| `/api/v1/notification-preferences` | `/api/notification-preferences`, `/api/notifications/preferences`, `/api/v1/notifications/preferences` | `PUT` | `Bearer JWT` | `@Valid UpdateNotificationPreferenceRequest` | `ApiResponse<NotificationPreferenceResponse>` |

### 1.3 Admin Delivery Audit Endpoints (`AdminNotificationDeliveryController`)

| Canonical v1 Path | Legacy / Alias Path | HTTP Method | Auth Requirement | Request Parameters | Response Schema |
|---|---|---|---|---|---|
| `/api/v1/admin/notification-deliveries` | `/api/admin/notification-deliveries` | `GET` | `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_INTERNAL_SERVICE` | `status` (optional), `userId` (optional), `page`, `size` (max `50`) | `ApiResponse<PageResponse<NotificationDeliveryResponse>>` |
| `/api/v1/admin/notification-deliveries/stats` | `/api/admin/notification-deliveries/stats` | `GET` | `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_INTERNAL_SERVICE` | None | `ApiResponse<Map<String, Object>>` |
| `/api/v1/admin/notification-deliveries/{id}` | `/api/admin/notification-deliveries/{id}` | `GET` | `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_INTERNAL_SERVICE` | Path: `id` (`Long`) | `ApiResponse<NotificationDeliveryResponse>` |

### 1.4 Internal Service-to-Service Endpoints (`InternalNotificationController`)

| Canonical v1 Path | Legacy / Alias Path | HTTP Method | Auth Requirement | Headers Supported | Request Body | Response Schema |
|---|---|---|---|---|---|---|
| `/internal/v1/notifications/create` | `/internal/notifications/create` | `POST` | `X-Internal-Service-Key` | `Idempotency-Key`, `X-Idempotency-Key`, `X-Correlation-ID`, `X-Tenant-Id`, `X-Caller-Service` | `@Valid CreateNotificationCommand` | `ApiResponse<NotificationResponse>` |
| `/internal/v1/notifications/dispatch` | `/internal/notifications/dispatch` | `POST` | `X-Internal-Service-Key` | `X-Tenant-Id`, `X-Caller-Service` | `@Valid NotificationDispatchRequest` | `ApiResponse<NotificationEvent>` |
| `/internal/v1/notifications/webhook` | `/internal/notifications/webhook` | `POST` | `X-Internal-Service-Key` | `X-Tenant-Id`, `X-Caller-Service` | `@Valid WebhookDispatchRequest` | `ApiResponse<WebhookDeliveryRecord>` |

---

## 2. Canonical Request & Response DTO Schemas

### 2.1 `NotificationResponse`
- `id` (`Long`, non-null)
- `type` (`NotificationType` enum)
- `channel` (`NotificationChannel`: `IN_APP`, `EMAIL`, `BOTH`)
- `title` (`String`)
- `message` (`String`)
- `status` (`NotificationStatus`: `UNREAD`, `READ`)
- `relatedResourceType` (`RelatedResourceType`: `APPLICATION`, `INTERVIEW`, `JOB`, `GENERAL`)
- `relatedResourceId` (`Long`, nullable)
- `sourceEventId` (`String`, nullable)
- `correlationId` (`String`, nullable)
- `createdAt` (`LocalDateTime`, ISO-8601)
- `readAt` (`LocalDateTime`, nullable)
- `expiresAt` (`LocalDateTime`, nullable)

### 2.2 `CreateNotificationCommand`
- `@JsonIgnoreProperties(ignoreUnknown = true)`
- `tenantId` (`Long`, optional; falls back to `InternalTenantContext.getCompanyId()`)
- `userId` (`Long`, `@NotNull`)
- `userEmail` (`String`, `@Size(max = 255)`)
- `recipientEmail` (`String`, `@Size(max = 255)`)
- `type` (`NotificationType`, `@NotNull`)
- `channel` (`NotificationChannel`, defaults to `IN_APP`)
- `title` (`String`, `@NotBlank`, `@Size(max = 200)`)
- `message` (`String`, `@NotBlank`, `@Size(max = 2000)`)
- `relatedResourceType` (`RelatedResourceType`, optional)
- `relatedResourceId` (`Long`, optional)
- `idempotencyKey` (`String`, `@Size(max = 255)`, populated from `Idempotency-Key` / `X-Idempotency-Key` header if omitted in body)
- `sourceEventId` (`String`, `@Size(max = 120)`)
- `correlationId` (`String`, `@Size(max = 120)`, populated from `X-Correlation-ID` header if omitted in body)
- `expiresAt` (`LocalDateTime`, optional)

### 2.3 `UpdateNotificationPreferenceRequest`
- `@JsonIgnoreProperties(ignoreUnknown = true)`
- `enabled` (`Boolean`, `@NotNull`)
- `applicationNotificationsEnabled` (`Boolean`, `@NotNull`)
- `applicationStatusNotificationsEnabled` (`Boolean`, `@NotNull`)
- `interviewNotificationsEnabled` (`Boolean`, `@NotNull`)
- `interviewReminderNotificationsEnabled` (`Boolean`, `@NotNull`)
- `generalNotificationsEnabled` (`Boolean`, `@NotNull`)
- `emailNotificationsEnabled`, `inAppNotificationsEnabled`, `verificationNotificationsEnabled`, `deadlineReminderNotificationsEnabled`, `calendarEventNotificationsEnabled`, `calendarReminderNotificationsEnabled` (`Boolean`, optional)
- `calendarReminderLeadTimeMinutes` (`Integer`, optional, `@Min(1) @Max(10080)`)

### 2.4 `UnreadNotificationCountResponse`
- `unreadCount` (`long`) — Canonical v1 field
- `count` (`long`) — Backward-compatible alias for legacy frontend badges

