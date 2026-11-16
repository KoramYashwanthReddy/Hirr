# notification security audit

- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L30 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")
- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L30 SUPERADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")

- SUPERADMIN absent from global Role enum; authority mapping UNKNOWN.

Verify global security, tenant/resource ownership and denied behavior.
