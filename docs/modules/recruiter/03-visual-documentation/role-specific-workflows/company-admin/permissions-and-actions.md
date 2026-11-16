# COMPANY_ADMIN permission evidence in recruiter

- src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java:L62 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
