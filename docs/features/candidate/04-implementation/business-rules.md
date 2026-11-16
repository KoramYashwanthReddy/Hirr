# candidate business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/candidate/interviewprep/entity/PrepPlanStatus.java
- src/main/java/com/hyrrapp/modules/candidate/interviewprep/entity/PrepResourceType.java
- src/main/java/com/hyrrapp/modules/candidate/planner/entity/ReminderStatus.java
- src/main/java/com/hyrrapp/modules/candidate/planner/entity/ReminderType.java

Transitions require method-level verification.
