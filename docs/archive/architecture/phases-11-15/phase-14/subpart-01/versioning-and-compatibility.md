# Module 14 — API Versioning & Backward Compatibility

## 1. Versioning Strategy

The HirrApp Notification Service implements **URI Path Versioning (`/api/v1/**` and `/internal/v1/**`) with Dual-Mapped Legacy Alias Support**:

1. **Canonical v1 Paths**:
   - `/api/v1/notifications/**`
   - `/api/v1/notification-preferences/**`
   - `/api/v1/admin/notification-deliveries/**`
   - `/internal/v1/notifications/**`
2. **Legacy Unversioned Paths (Preserved for Existing Frontend & Monolith Callers)**:
   - `/api/notifications/**`
   - `/api/notification-preferences/**`
   - `/api/admin/notification-deliveries/**`
   - `/internal/notifications/**`

---

## 2. Frontend Compatibility Preservation

Inspection of active frontend callers verified the following contract dependencies:
- `frontend/app/user/notifications/notifications.api.js`:
  - `GET /api/notifications?page=...&size=...&sortDirection=...`
  - `GET /api/notifications/unread?page=...&size=...`
  - `GET /api/notifications/unread-count`
  - `PATCH /api/notifications/{id}/read`
  - `PATCH /api/notifications/read-all`
  - `DELETE /api/notifications/{id}`
  - `GET /api/notifications/preferences`
  - `PUT /api/notifications/preferences`
- `frontend/app/company-owner/layout/notifications/notifications.api.js`:
  - Uses the same `/api/notifications/**` routes and inspects both `data.unreadCount` and `data.count`.

### Compatibility Measures Implemented
- **Dual Field Population in `UnreadNotificationCountResponse`**: Both `unreadCount` and `count` are populated identically (`UnreadNotificationCountResponse.of(count)`), ensuring neither candidate UI nor company-owner UI breaks.
- **Multi-Verb Support on Read & Dismiss Actions**:
  - `/{id}/read` accepts `PATCH` (canonical), `POST`, and `PUT` (legacy Module 24 compatibility).
  - `/read-all` accepts `PATCH` (canonical) and `POST`.
  - `/{id}/dismiss` accepts `POST` and `DELETE`.
- **Preference Path Aliasing**: Preferences can be queried and updated via `/api/v1/notification-preferences`, `/api/notification-preferences`, `/api/v1/notifications/preferences`, and `/api/notifications/preferences`.

---

## 3. Forward & Backward Schema Evolution Rules

1. **Tolerant Reader Pattern (`@JsonIgnoreProperties(ignoreUnknown = true)`)**:
   - Applied to `CreateNotificationCommand`, `UpdateNotificationPreferenceRequest`, `NotificationDispatchRequest`, and `WebhookDispatchRequest`.
   - Callers sending newly introduced optional fields will not trigger HTTP `400` deserialization failures on current `v1` endpoints.
2. **Additive-Only `v1` Evolution**:
   - Existing required response fields in `NotificationResponse`, `NotificationPreferenceResponse`, `UnreadNotificationCountResponse`, and `NotificationDeliveryResponse` must never be removed or renamed within `v1`.
   - Breaking structural changes require introducing `/api/v2/notifications/**` while keeping `/api/v1/notifications/**` active during a documented deprecation window.

