# duplicate business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L137 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L137 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L137 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L160 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L160 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L160 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L172 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L172 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L172 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/duplicate/model/DuplicateDetectionStatus.java
- src/main/java/com/hyrrapp/modules/duplicate/model/DuplicateSubjectType.java

Transitions require method-level verification.
