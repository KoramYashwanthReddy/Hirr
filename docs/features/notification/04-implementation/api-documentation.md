# notification mapping source index

Mapping source lines 15, not unique endpoint count.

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

DTO candidates:

- src/main/java/com/hyrrapp/modules/notification/dto/NotificationPreferenceResponse.java
- src/main/java/com/hyrrapp/modules/notification/dto/NotificationResponse.java
- src/main/java/com/hyrrapp/modules/notification/dto/UnreadNotificationCountResponse.java
- src/main/java/com/hyrrapp/modules/notification/dto/UpdateNotificationPreferenceRequest.java
