# Module 14 — Notification API Contract Architecture

## 1. Executive Summary

Module 14 establishes canonical, versioned, backward-compatible, and strictly validated REST and service-to-service (S2S) API contracts for the standalone Notification Service (`services/hyrrapp-notification-service`) and its monolith proxy bridge (`src/main/java/com/hyrrapp/notification/`).

The API architecture enforces:
- **Dual-Path URI Versioning**: Every public, preference, administrative, and internal endpoint supports canonical `/api/v1/**` and `/internal/v1/**` paths alongside backward-compatible unversioned `/api/notifications/**`, `/api/notification-preferences/**`, `/api/admin/notification-deliveries/**`, and `/internal/notifications/**` paths.
- **Strict Separation of Persistence Entities & Wire DTOs**: Public user endpoints return `NotificationResponse`, `NotificationPreferenceResponse`, `UnreadNotificationCountResponse`, and `NotificationDeliveryResponse` wrapped in `ApiResponse<T>` and `PageResponse<T>`, preventing internal database fields (`userEmail`, `idempotencyKey`, `tenantId`) from leaking to user clients.
- **Standardized Error & Validation Contract**: `NotificationExceptionHandler` maps bean validation failures (`MethodArgumentNotValidException`), malformed parameter types (`MethodArgumentTypeMismatchException`), unreadable/unknown enum JSON bodies (`HttpMessageNotReadableException`), and domain validation errors (`IllegalArgumentException`) to HTTP `400 Bad Request` (`BAD_REQUEST`) with structured field diagnostics and zero stack trace or SQL leakage.
- **End-to-End Tenant & User Ownership Isolation**: `NotificationJwtAuthenticationFilter` extracts `userId`, `email`, `role`, and `companyId` from JWT tokens or gateway headers (`X-User-Id`, `X-Company-Id`), binds `InternalTenantContext` for the request lifecycle, and enforces `404 Not Found` (`RESOURCE_NOT_FOUND`) on any cross-user or cross-tenant ID access attempt.

---

## 2. Deployment & Boundary Topology

```
+-----------------------------------------------------------------------------------+
|Browser / Frontend Clients                                                         |
|  - frontend/app/user/notifications/notifications.api.js                           |
|  - frontend/app/company-owner/layout/notifications/notifications.api.js           |
+-----------------------------------------+-----------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|API Gateway (`services/hyrrapp-gateway`, Port 8080)                                |
|  - Routes: /api/notifications/**, /api/v1/notifications/**,                       |
|            /api/notification-preferences/**, /api/v1/notification-preferences/**, |
|            /api/admin/notification-deliveries/**, /ws/**                          |
|  - Propagates: Authorization (Bearer JWT), X-Correlation-ID, X-Company-Id         |
+-----------------------------------------+-----------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|Standalone Notification Microservice (`services/hyrrapp-notification-service:8086`)|
|  - NotificationController (/api/notifications, /api/v1/notifications)             |
|  - NotificationPreferenceController (/api/notification-preferences, /api/v1/...)  |
|  - AdminNotificationDeliveryController (/api/admin/notification-deliveries, ...)  |
|  - InternalNotificationController (/internal/notifications, /internal/v1/...)     |
|  - NotificationExceptionHandler (Canonical Error Envelope)                        |
|  - Dedicated PostgreSQL Store (`localhost:5438/notification_db`)                  |
+-----------------------------------------------------------------------------------+
```

---

## 3. Core Architectural Principles

1. **Contract-First DTO Boundary**:
   - Request payloads (`CreateNotificationCommand`, `UpdateNotificationPreferenceRequest`, `NotificationDispatchRequest`, `WebhookDispatchRequest`) annotate `@JsonIgnoreProperties(ignoreUnknown = true)` so additive producer fields never trigger deserialization failures during rolling deployments.
2. **Bounded Pagination**:
   - All paginated endpoints (`GET /api/v1/notifications`, `GET /api/v1/notifications/unread`, `GET /api/v1/admin/notification-deliveries`) clamp negative `page` values to `0` and cap `size` at `MAX_PAGE_SIZE = 50`.
3. **Idempotent Mutation Semantics**:
   - `PATCH /api/v1/notifications/{id}/read` is idempotent: marking an already-`READ` notification returns `200 OK` without overwriting the original `readAt` timestamp.
   - `POST /internal/v1/notifications/create` deduplicates retries using `command.idempotencyKey`, `Idempotency-Key`, or `X-Idempotency-Key` headers backed by the `uk_notifications_idempotency_key` database constraint.

