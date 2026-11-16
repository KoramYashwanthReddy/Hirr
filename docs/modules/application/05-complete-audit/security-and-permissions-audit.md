# application security audit

- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L20 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/AdminJobApplicationController.java:L20 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L33 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L33 HIRING_MANAGER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L33 COMPANY_OWNER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L33 COMPANY_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L33 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java:L33 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L22 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L22 HIRING_MANAGER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L22 COMPANY_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L22 COMPANY_OWNER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L22 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java:L22 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L24 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L24 HIRING_MANAGER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L24 COMPANY_OWNER @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L24 COMPANY_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L24 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/application/transparency/controller/RecruiterResponseCommitmentController.java:L24 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
