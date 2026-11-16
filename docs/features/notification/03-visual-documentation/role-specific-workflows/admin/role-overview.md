# ADMIN — notification

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L30 @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")
