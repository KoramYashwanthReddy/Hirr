# COMPANY_ADMIN permission evidence in fraudqueue

- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
