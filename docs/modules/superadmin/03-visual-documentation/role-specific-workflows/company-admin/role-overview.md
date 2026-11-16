# COMPANY_ADMIN — superadmin

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L47 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L71 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L85 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/superadmin/controller/CanonicalAuditController.java:L120 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
