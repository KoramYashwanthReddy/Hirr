# SUPER_ADMIN — duplicate

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L137 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L160 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L172 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
