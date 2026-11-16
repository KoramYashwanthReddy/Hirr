# MODERATOR permission evidence in superadmin

- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L63 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L70 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java:L81 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
