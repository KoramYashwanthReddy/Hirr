# fraudqueue security audit

- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 COMPANY_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
