# Module 34 — In-App Notification Integration

## 1. Inbox Architecture
In-app notifications allow recruiters, hiring managers, and candidates to receive instantaneous updates directly within the HirrApp web application and mobile interface.

- **Storage:** Persisted in `notifications` via `NotificationService.createNotification(CreateNotificationCommand)`.
- **Deduplication:** An idempotency key (`inapp-{deliveryIdempotencyKey}`) is attached to ensure duplicate in-app alerts are never created.
- **Real-Time Push:** Once created, notifications trigger WebSocket events to connected frontend clients, immediately updating the unread notification badge.
- **Read State Management:** Supports `markAsRead`, `markAllAsRead`, and unread count queries via canonical `/api/v1/notifications` endpoints.

