# notification frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L28 — @RequestMapping({"/api/admin/notification-deliveries", "/api/v1/admin/notification-deliveries"})
- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L37 — @GetMapping
- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L59 — @GetMapping("/stats")
- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L78 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L32 — @RequestMapping({"/api/notifications", "/api/v1/notifications"})
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L56 — @GetMapping
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L68 — @GetMapping("/unread")
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L80 — @GetMapping("/unread-count")
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L88 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L128 — @GetMapping(value = "/stream", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L179 — @GetMapping("/push/vapid-public-key")
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L203 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationController.java:L212 — @GetMapping("/preferences")
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationPreferenceController.java:L19 — @RequestMapping({"/api/notification-preferences", "/api/v1/notification-preferences"})
- src/main/java/com/hyrrapp/modules/notification/controller/NotificationPreferenceController.java:L25 — @GetMapping

Frontend candidates:

- frontend\app\company-owner\layout\notifications\notifications.api.js
- frontend\app\company-owner\layout\notifications\notifications.css
- frontend\app\company-owner\layout\notifications\notifications.html
- frontend\app\company-owner\layout\notifications\notifications.js
- frontend\app\hiring-manager\notifications\index.html
- frontend\app\interviewer\notifications\notifications.api.js
- frontend\app\interviewer\notifications\notifications.css
- frontend\app\interviewer\notifications\notifications.html
- frontend\app\interviewer\notifications\notifications.js
- frontend\app\recruiter\notifications\notifications.api.js
- frontend\app\recruiter\notifications\notifications.css
- frontend\app\recruiter\notifications\notifications.html
- frontend\app\recruiter\notifications\notifications.js
- frontend\app\superadmin\notification-control-center\api.js
- frontend\app\superadmin\notification-control-center\index.html
- frontend\app\superadmin\notification-control-center\script.js
- frontend\app\superadmin\notification-control-center\style.css
- frontend\app\support-notification-governance\dashboard.api.js
- frontend\app\support-notification-governance\dashboard.css
- frontend\app\support-notification-governance\dashboard.html

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as notification controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
