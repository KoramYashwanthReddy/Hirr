# REVIEWER permission evidence in company

- src/main/java/com/hyrrapp/modules/company/controller/VerificationBackgroundJobController.java:L34 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_ADMIN', 'REVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationBackgroundJobController.java:L45 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_ADMIN', 'REVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationBackgroundJobController.java:L71 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_ADMIN', 'REVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationBackgroundJobController.java:L83 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'REVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationBackgroundJobController.java:L97 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'REVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationBackgroundJobController.java:L111 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'REVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/VerificationBackgroundJobController.java:L127 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'REVIEWER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
