# recruiter security audit

- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L62 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L62 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L62 COMPANY_OWNER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L62 COMPANY_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L62 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
