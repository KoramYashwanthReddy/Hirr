# Notification & Email Gateway API Compatibility Assessment

**Document Reference:** `HIRR-NOTIF-MOD-05-COMPATIBILITY`  
**Module Identifier:** `Module 05` (Fixed 50-Module Roadmap)  
**Target Clients:** Web Frontend (`frontend/app/user/notifications/`), Mobile ATS Clients, Super-Admin UI  
**Author:** Senior API Architect & Frontend Integration Specialist  
**Date:** October 31, 2026  
**Status:** APPROVED FOR MODULE 05  

---

## 1. Client Contract Compatibility Audit

Forensic inspection of frontend clients in `frontend/app/user/notifications/` verified exact JSON schema parity between the monolith and microservice endpoints:

### 1.1 Unread Count Endpoint (`GET /api/notifications/unread-count`)
- **Monolith Response:**
  ```json
  { "count": 3 }
  ```
- **Microservice Response (`UnreadNotificationCountResponse.java`):**
  ```json
  { "count": 3 }
  ```
- **Parity Result:** **100% IDENTICAL**. Zero breaking changes.

### 1.2 Paginated Notification List (`GET /api/notifications?page=0&size=20`)
- **Response Format:** Spring Data `Page<NotificationResponse>` with JSON fields:
  `id`, `title`, `message`, `type`, `status` (`UNREAD`/`READ`), `createdAt`, `relatedResourceType`, `relatedResourceId`.
- **Parity Result:** **100% IDENTICAL**. Both implementations map identical enum types and timestamps.

### 1.3 Mark as Read (`PATCH /api/notifications/{id}/read`)
- **Status Code:** HTTP `200 OK`.
- **Response:** Updated notification object with `status: "READ"`.
- **Parity Result:** **100% IDENTICAL**.

### 1.4 Notification Preferences (`GET /api/notification-preferences`)
- **Response Format:** `NotificationPreferenceResponse` containing `emailNotifications`, `quietHoursEnabled`, `quietHoursStart`, `quietHoursEnd`, `timezone`.
- **Parity Result:** **100% IDENTICAL**.

---

## 2. Server-Sent Events (SSE) Streaming Compatibility

- **Path:** `/api/notifications/stream?ticket={ephemeralTicket}`
- **Protocol:** `text/event-stream` with 15-second heartbeat comments (`: ping

`).
- **Client Handling:** Browser `EventSource` in `notifications.js` receives standard named events (`notification`, `unread_count`) with automatic replay using `Last-Event-ID`.
- **Parity Result:** Fully supported in microservice via `NotificationStreamTicketService`.
