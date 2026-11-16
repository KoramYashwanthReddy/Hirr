# MODERATOR permission evidence in company

- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L21 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L92 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L108 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationReportController.java:L29 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'MODERATOR', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationReportController.java:L69 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationSlaController.java:L22 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
