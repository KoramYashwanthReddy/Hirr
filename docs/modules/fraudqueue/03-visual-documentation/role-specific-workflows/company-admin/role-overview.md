# COMPANY_ADMIN — fraudqueue

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
