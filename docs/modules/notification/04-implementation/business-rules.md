# notification business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L30 @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")
- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L30 @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/notification/entity/NotificationStatus.java
- src/main/java/com/hyrrapp/modules/notification/entity/NotificationType.java
- src/main/java/com/hyrrapp/modules/notification/entity/RelatedResourceType.java

Transitions require method-level verification.
