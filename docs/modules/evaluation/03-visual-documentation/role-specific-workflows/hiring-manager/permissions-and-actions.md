# HIRING_MANAGER permission evidence in evaluation

- src/main/java/com/hyrrapp/modules/evaluation/controller/RecruiterFeedbackController.java:L30 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
