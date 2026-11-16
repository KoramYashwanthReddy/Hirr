# SUPERADMIN — notification

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L30 @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")
