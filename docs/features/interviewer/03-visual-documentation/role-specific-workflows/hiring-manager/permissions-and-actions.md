# HIRING_MANAGER permission evidence in interviewer

- src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java:L48 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
