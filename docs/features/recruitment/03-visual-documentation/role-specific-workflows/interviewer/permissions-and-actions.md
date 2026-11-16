# INTERVIEWER permission evidence in recruitment

- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentDocumentController.java:L35 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentTaskController.java:L32 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentWorkflowController.java:L32 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
