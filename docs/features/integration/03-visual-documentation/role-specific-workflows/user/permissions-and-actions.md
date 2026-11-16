# USER permission evidence in integration

- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationChangeApprovalController.java:L56 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L32 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L42 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L84 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L95 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
