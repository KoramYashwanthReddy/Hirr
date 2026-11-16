# ADMIN — recommendation

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L39 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L64 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L89 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L112 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L137 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L154 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L184 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L203 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java:L225 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L34 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L41 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L48 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java:L80 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java:L27 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java:L48 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L81 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java:L95 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationHistoryController.java:L45 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationObservabilityController.java:L41 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationObservabilityController.java:L53 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationObservabilityController.java:L67 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationObservabilityController.java:L92 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationRankingController.java:L81 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationRankingController.java:L104 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/recommendation/event/controller/RecommendationEventOperationsController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
