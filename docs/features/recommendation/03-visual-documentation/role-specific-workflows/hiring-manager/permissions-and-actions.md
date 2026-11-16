# HIRING_MANAGER permission evidence in recommendation

- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L76 @PreAuthorize("hasAnyRole('HIRING_MANAGER', 'RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L87 @PreAuthorize("hasAnyRole('INTERVIEWER', 'HIRING_MANAGER', 'RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
