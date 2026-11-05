# Notification API Contract Verification (Module 39)

## 1. Overview
This document details the verification of REST and real-time API contracts exposed by `hyrrapp-notification-service`, confirming backward compatibility, uniform response enveloping, error structure consistency, and frontend alignment.

## 2. API Contract Inventory

### 2.1 User Notification Endpoints
- `GET /api/notifications`
  - Response: `ApiResponse<PageResponse<NotificationResponse>>`
  - Envelopes:
    - `success`: boolean (`true`)
    - `message`: string (`"Notifications retrieved successfully"`)
    - `data`:
      - `content`: Array of `NotificationResponse`
      - `page`: integer (0-indexed)
      - `size`: integer (page size)
      - `totalElements`: long
      - `totalPages`: integer
      - `last`: boolean
      - `first`: boolean
- `GET /api/notifications/{id}`
  - Response: `ApiResponse<NotificationResponse>`
  - Error when missing/foreign: `404 Not Found`
- `PATCH /api/notifications/{id}/read` & `PUT /api/notifications/{id}/read`
  - Query params: `read=true` (or default `true`), `read=false` to unmark
  - Method Support: Supports both `PATCH` and `PUT` for complete frontend backward compatibility.
  - Response: `ApiResponse<NotificationResponse>`
- `PATCH /api/notifications/read-all` & `POST /api/notifications/read-all`
  - Response: `ApiResponse<Map<String, Object>>` containing `markedCount`
- `GET /api/notifications/unread-count`
  - Response: `ApiResponse<UnreadNotificationCountResponse>` containing `unreadCount` and `hasUnread`
- `DELETE /api/notifications/{id}`
  - Response: `ApiResponse<Void>`

### 2.2 User Preference & Feature Catalog Endpoints
- `GET /api/notification-preferences`
  - Response: `ApiResponse<NotificationPreferenceResponse>`
- `PUT /api/notification-preferences`
  - Body: `UpdateNotificationPreferenceRequest`
  - Response: `ApiResponse<NotificationPreferenceResponse>`
- `GET /api/notification-features`
  - Response: `ApiResponse<List<NotificationFeatureCatalogEntry>>`

### 2.3 Real-Time Streaming & WebPush Endpoints
- `POST /api/notifications/stream-ticket`
  - Response: `ApiResponse<Map<String, String>>` containing `ticket` (UUID) with short TTL (60s)
- `GET /api/notifications/stream?ticket={ticket}`
  - Protocol: Server-Sent Events (`text/event-stream`)
  - Authentication: Single-use ticket validated and consumed upon connection opening.
- `GET /api/notifications/vapid-public-key`
  - Response: `ApiResponse<Map<String, String>>` containing base64url encoded VAPID public key.

### 2.4 Administrative & Disaster Recovery Endpoints
- `GET /api/admin/observability/recovery/status`
  - Role: `hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')`
  - Response: `ApiResponse<RecoveryStatusSummary>`
- `POST /api/admin/observability/recovery/mode?mode={mode}&actor={actor}&reason={reason}`
  - Modes: `NORMAL`, `DRAINING`, `DISPATCH_PAUSED`, `RESTORE_IN_PROGRESS`, `READ_ONLY`
  - Response: `ApiResponse<RecoveryModeAuditEntry>`
- `POST /api/admin/observability/recovery/reconcile-deliveries`
  - Response: `ApiResponse<DeliveryReconciliationSummary>`
- `POST /api/admin/observability/recovery/sanitize-cache`
  - Response: `ApiResponse<CacheSanitizationSummary>`

## 3. Backward Compatibility & Error Envelopes
1. Standard Error Envelope (`ApiResponse.error(message, details)`):
   ```json
   {
     "success": false,
     "message": "Resource not found or access denied",
     "data": null,
     "timestamp": "2026-11-01T00:50:00Z"
   }
   ```
2. HTTP Status Code Mapping:
   - Authentication missing / invalid token: `401 Unauthorized`
   - Authorization / role insufficient: `403 Forbidden`
   - Entity not found / cross-tenant query: `404 Not Found`
   - Validation failure / bad command: `400 Bad Request`
   - Recovery mode active (dispatch paused): `503 Service Unavailable`

