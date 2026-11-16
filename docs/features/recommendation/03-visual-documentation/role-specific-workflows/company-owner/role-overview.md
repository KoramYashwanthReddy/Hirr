# COMPANY_OWNER — recommendation

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L184 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L34 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L48 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java:L75 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L81 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L95 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationRankingController.java:L81 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationRankingController.java:L104 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/event/controller/RecommendationEventOperationsController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L35 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L46 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L60 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L70 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L80 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L91 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L102 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L139 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java:L149 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/explainability/controller/RecommendationExplainabilityController.java:L96 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L76 @PreAuthorize("hasAnyRole('HIRING_MANAGER', 'RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L87 @PreAuthorize("hasAnyRole('INTERVIEWER', 'HIRING_MANAGER', 'RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L96 @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L106 @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java:L116 @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
