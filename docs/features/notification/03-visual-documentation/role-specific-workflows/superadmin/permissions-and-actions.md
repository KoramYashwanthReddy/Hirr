# SUPERADMIN permission evidence in notification

- src/main/java/com/hyrrapp/modules/notification/controller/AdminNotificationDeliveryController.java:L30 @PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
