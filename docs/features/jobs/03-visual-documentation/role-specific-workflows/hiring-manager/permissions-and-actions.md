# HIRING_MANAGER permission evidence in jobs

- src/main/java/com/hyrrapp/modules/jobs/responsiveness/controller/RecruiterResponsivenessController.java:L23 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
