# SUPER_ADMIN permission evidence in duplicate

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L137 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L160 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L172 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
