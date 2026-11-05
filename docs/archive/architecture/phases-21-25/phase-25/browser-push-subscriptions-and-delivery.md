# Module 25 — Browser Push Subscriptions and Delivery Architecture

## 1. Overview & Capability Boundary

Browser Push Notifications allow HirrApp to alert candidates, recruiters, and hiring managers when the application is not open in their active browser tab. 

### Core Distinctions
- **Server-Sent Events (SSE)**: Active in-session updates to an open browser tab.
- **Browser Push**: OS-level notifications delivered through the browser's Service Worker Push API and OS notification tray (e.g. Chrome, Firefox, Safari, Edge).

---

## 2. Subscription Lifecycle Management

```mermaid
sequenceDiagram
    autonumber
    participant User as User Action (Browser)
    participant SW as Service Worker (sw.js)
    participant PushSvc as Browser Push Service (PushManager)
    participant Backend as Notification Service Backend

    User->>User: Clicks "Enable Push Notifications"
    User->>PushSvc: Notification.requestPermission()
    PushSvc-->>User: Permission Granted
    
    User->>Backend: GET /api/v1/notifications/push/vapid-public-key
    Backend-->>User: Returns VAPID Public Key
    
    User->>SW: navigator.serviceWorker.register('/sw.js')
    User->>PushSvc: registration.pushManager.subscribe({applicationServerKey})
    PushSvc-->>User: PushSubscription(endpoint, p256dh, auth)
    
    User->>Backend: POST /api/v1/notifications/push/subscribe
    Backend->>Backend: Upsert notification_push_subscriptions\n(Enforce User ID & Tenant ID)
    Backend-->>User: HTTP 200 { status: "ACTIVE" }
    
    Note over User,Backend: Later: User revokes permission or clicks Unsubscribe
    User->>Backend: DELETE /api/v1/notifications/push/unsubscribe?endpoint=...
    Backend->>Backend: Set status = 'UNSUBSCRIBED'
    Backend-->>User: HTTP 200 Success
```

---

## 3. Subscription Persistence Model

Subscriptions are stored in `notification_push_subscriptions` (V9 migration):

| Column Name | Type | Description |
|:---|:---|:---|
| `id` | `BIGSERIAL PRIMARY KEY` | Internal surrogate identifier |
| `user_id` | `BIGINT NOT NULL` | Owning authenticated user |
| `tenant_id` | `BIGINT` | Tenant context for isolation |
| `endpoint` | `VARCHAR(1024) NOT NULL` | Provider delivery URL (e.g. `https://fcm.googleapis.com/...`) |
| `p256dh_key` | `VARCHAR(255) NOT NULL` | Public key for payload encryption (ECDH) |
| `auth_key` | `VARCHAR(255) NOT NULL` | Authentication secret token |
| `device_type` | `VARCHAR(64)` | `DESKTOP`, `MOBILE`, `TABLET` |
| `status` | `VARCHAR(32) NOT NULL` | `ACTIVE`, `INACTIVE`, `EXPIRED`, `UNSUBSCRIBED` |
| `last_delivery_attempt_at` | `TIMESTAMP WITH TIME ZONE` | Telemetry timestamp |
| `last_delivery_status` | `VARCHAR(32)` | `DELIVERED`, `FAILED`, `EXPIRED` |

A unique constraint `uk_push_sub_user_endpoint (user_id, endpoint)` prevents duplicate registrations. If a user re-subscribes or rotates keys, the existing record is updated in place.

---

## 4. Multi-Policy Pre-Flight Enforcement

Before any push message is prepared for outbound dispatch, `BrowserPushNotificationService` enforces four strict verification checks:

1. **User Notification Preference Check (Module 23)**:
   - Queries `NotificationPreference`.
   - If `enabled = false` or `inAppNotificationsEnabled = false`, push dispatch is suppressed.
2. **Quiet Hours Evaluation (Module 23)**:
   - Evaluates user's localized timezone and quiet hours window (`quietHoursStart` to `quietHoursEnd`).
   - If in quiet hours and the notification is non-critical, push is suppressed to avoid waking users at night.
3. **Communication Purpose & Consent Policy Check (Module 15)**:
   - `NotificationConsentPolicyEvaluator.evaluate(userId, notificationType)` checks whether the candidate has opted out of recruitment or marketing notifications.
   - Non-essential notifications for opted-out users are halted immediately.
4. **Suppression List Check (Module 22)**:
   - Evaluates `EmailSuppressionAndRecoveryService` to verify that the recipient email is not subject to a hard bounce, spam complaint, or administrative block.

---

## 5. Payload Privacy Invariants

To comply with enterprise privacy mandates and GDPR/CCPA regulations, **sensitive recruitment data is never placed in push notification payloads**. Lock screens and browser banners are visible to unauthorized observers.

### Prohibited Content:
- Candidate names, resume details, interview evaluations, salary expectations, rejection notes.

### Permitted Minimal Push Payload:
```json
{
  "title": "HirrApp Notification",
  "body": "You have a new update regarding your recruitment application.",
  "notificationId": 8042,
  "category": "APPLICATION",
  "url": "/app/user/notifications/"
}
```
When the user clicks the notification in their OS tray, the service worker navigates them to the authenticated application, where full details are loaded via secured REST endpoints.

---

## 6. Service Worker Implementation (`sw.js`)

Located at `/frontend/sw.js`:
- **Push Event**:
  ```javascript
  self.addEventListener('push', (event) => {
      const payload = event.data ? event.data.json() : {};
      const options = {
          body: payload.body || 'You have an update in HirrApp.',
          icon: '/images/icons/icon-192.png',
          badge: '/images/icons/badge-72.png',
          tag: 'hyrrapp-notif-' + (payload.notificationId || 'latest'),
          renotify: true,
          data: { url: payload.url || '/app/user/notifications/' }
      };
      event.waitUntil(self.registration.showNotification(payload.title || 'HirrApp', options));
  });
  ```
- **Notification Click Event**: Focuses existing open browser window or opens `/app/user/notifications/`.

---

## 7. Production Prerequisites & Blockers

In local development and test environments, `hyrrapp.notification.push.enabled` defaults to `false` with placeholder VAPID keys. For production deployment:
1. Valid VAPID keys must be generated (`openssl ecparam -name prime256v1 -genkey`) and provided via environment variables `HIRR_NOTIFICATION_VAPID_PUBLIC_KEY` and `HIRR_NOTIFICATION_VAPID_PRIVATE_KEY`.
2. Secure Context (HTTPS) is mandatory per W3C specification; browsers disable service worker push over plain HTTP (except `localhost`).

