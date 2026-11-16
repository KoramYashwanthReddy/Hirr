# candidate security audit

- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 CANDIDATE @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 USER @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 ADMIN @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 SUPER_ADMIN @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")

- CANDIDATE absent from global Role enum; authority mapping UNKNOWN.

Verify global security, tenant/resource ownership and denied behavior.
