# duplicate security audit

- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L137 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L137 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L137 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L160 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L160 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L160 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L172 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L172 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/duplicate/controller/DuplicateDetectionController.java:L172 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
