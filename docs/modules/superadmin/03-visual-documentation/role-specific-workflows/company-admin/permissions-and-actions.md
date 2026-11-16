# COMPANY_ADMIN permission evidence in superadmin

- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L47 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L71 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L85 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L120 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
