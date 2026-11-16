# recommendation backend source inventory

- src/main/java/com/hyrrapp/modules/recommendation/analytics/controller/RecommendationAnalyticsController.java
- src/main/java/com/hyrrapp/modules/recommendation/cache/controller/RecommendationCacheOperationsController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateDiscoveryController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateJobMatchingController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/CandidateNextActionController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/CareerIntelligenceController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/HiringActionRecommendationController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/InterviewPrepRecommendationController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationConfigController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationDiversityController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedbackController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationFeedController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationHistoryController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationObservabilityController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationPreferenceController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationRankingController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/RecommendationTrackingController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/SkillGapRecommendationController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/TalentPoolRecommendationController.java
- src/main/java/com/hyrrapp/modules/recommendation/controller/UserInterestProfileController.java
- src/main/java/com/hyrrapp/modules/recommendation/event/controller/RecommendationEventOperationsController.java
- src/main/java/com/hyrrapp/modules/recommendation/experiment/controller/RecommendationExperimentController.java
- src/main/java/com/hyrrapp/modules/recommendation/explainability/controller/RecommendationExplainabilityController.java
- src/main/java/com/hyrrapp/modules/recommendation/governance/controller/RecommendationGovernanceController.java
- src/main/java/com/hyrrapp/modules/recommendation/integration/controller/RecommendationIntegrationController.java
- src/main/java/com/hyrrapp/modules/recommendation/scheduler/controller/RecommendationSchedulerOperationsController.java

Services:

- src/main/java/com/hyrrapp/modules/recommendation/analytics/service/RecommendationQualityAnalyticsService.java
- src/main/java/com/hyrrapp/modules/recommendation/cache/service/RecommendationCacheService.java
- src/main/java/com/hyrrapp/modules/recommendation/event/service/RecommendationEventUpdateService.java
- src/main/java/com/hyrrapp/modules/recommendation/experiment/service/RecommendationExperimentService.java
- src/main/java/com/hyrrapp/modules/recommendation/explainability/service/ExplainableMatchScoringService.java
- src/main/java/com/hyrrapp/modules/recommendation/explainability/service/RecommendationExplainabilityService.java
- src/main/java/com/hyrrapp/modules/recommendation/governance/service/RecommendationGovernanceService.java
- src/main/java/com/hyrrapp/modules/recommendation/integration/service/RecommendationIntegrationService.java
- src/main/java/com/hyrrapp/modules/recommendation/resilience/RecommendationResilienceService.java
- src/main/java/com/hyrrapp/modules/recommendation/scheduler/service/RecommendationBackgroundTaskService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/CandidateCareerInsightsService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/CandidateDiscoveryService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/CandidateJobMatchingService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/CareerIntelligenceService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/CompanyRecommendationService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/HiringActionRecommendationService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/InterviewPrepRecommendationService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/JobRecommendationService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/PeopleRecommendationService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationActivitySignalService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationConfigService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationDataRetentionService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationDiversityFreshnessService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationFeedbackService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationHistoryService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationPersistenceService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationPreferenceService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationTrackingService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/SimilarCandidateService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/SimilarJobRecommendationService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/SkillGapRecommendationService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/TalentPoolRecommendationService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/UnifiedRecommendationRankingService.java
- src/main/java/com/hyrrapp/modules/recommendation/service/UserInterestProfilingService.java

Repositories:

- src/main/java/com/hyrrapp/modules/recommendation/analytics/repository/RecommendationMetricSnapshotRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/experiment/repository/ExperimentAssignmentRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/experiment/repository/ExperimentAuditLogRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/experiment/repository/ExperimentExposureRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/experiment/repository/ExperimentVariantRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/experiment/repository/RecommendationExperimentRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/governance/repository/RecommendationEvaluationRunRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/governance/repository/RecommendationFairnessAssessmentRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/governance/repository/RecommendationGovernanceAuditRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/governance/repository/RecommendationGovernanceFindingRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/CandidateJobMatchRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/RecommendationActivityRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/RecommendationConfigRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/RecommendationFeedbackRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/RecommendationHistoryRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/RecommendationImpressionRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/RecruiterTaskRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/UserInterestDimensionRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/UserInterestProfileRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/UserLearningObjectiveRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/UserRecommendationPreferenceRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/repository/UserSavedJobRepository.java
- src/main/java/com/hyrrapp/modules/recommendation/scheduler/repository/RecommendationBackgroundTaskRepository.java

Entity=4, DTO=128. Behavior is not inferred from names.
