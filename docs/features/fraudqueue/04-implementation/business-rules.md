# fraudqueue business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/fraudqueue/controller/FraudReviewQueueController.java:L26 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'RECRUITER')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/fraudqueue/model/CaseStatus.java
- src/main/java/com/hyrrapp/modules/fraudqueue/model/DecisionType.java
- src/main/java/com/hyrrapp/modules/fraudqueue/model/EnforcementActionType.java
- src/main/java/com/hyrrapp/modules/fraudqueue/model/EnforcementStatus.java
- src/main/java/com/hyrrapp/modules/fraudqueue/model/NoteType.java
- src/main/java/com/hyrrapp/modules/fraudqueue/model/SubjectType.java

Transitions require method-level verification.
