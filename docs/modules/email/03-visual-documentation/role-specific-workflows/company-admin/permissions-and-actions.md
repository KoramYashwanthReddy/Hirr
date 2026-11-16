# COMPANY_ADMIN permission evidence in email

- src/main/java/com/hyrrapp/modules/email/controller/EmailTemplateAdminController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
