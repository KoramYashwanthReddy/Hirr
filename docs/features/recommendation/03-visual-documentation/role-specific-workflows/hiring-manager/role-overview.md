# HIRING_MANAGER — recommendation

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L76 @PreAuthorize("hasAnyRole('HIRING_MANAGER', 'RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L87 @PreAuthorize("hasAnyRole('INTERVIEWER', 'HIRING_MANAGER', 'RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
