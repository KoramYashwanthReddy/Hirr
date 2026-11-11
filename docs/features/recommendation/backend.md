# Recommendation backend

## Implementation inventory

The core package contains **350 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `CandidateDiscoveryController.java`
- `CandidateJobMatchingController.java`
- `CandidateNextActionController.java`
- `CareerIntelligenceController.java`
- `HiringActionRecommendationController.java`
- `InterviewPrepRecommendationController.java`
- `RecommendationAnalyticsController.java`
- `RecommendationCacheOperationsController.java`
- `RecommendationConfigController.java`
- `RecommendationDiversityController.java`
- `RecommendationEventOperationsController.java`
- `RecommendationExperimentController.java`
- `RecommendationExplainabilityController.java`
- `RecommendationFeedbackController.java`
- `RecommendationFeedController.java`
- `RecommendationGovernanceController.java`
- `RecommendationHistoryController.java`
- `RecommendationIntegrationController.java`
- `RecommendationObservabilityController.java`
- `RecommendationPreferenceController.java`
- `RecommendationRankingController.java`
- `RecommendationSchedulerOperationsController.java`
- `RecommendationTrackingController.java`
- `SkillGapRecommendationController.java`
- `TalentPoolRecommendationController.java`
- `UserInterestProfileController.java`

### Service and use-case types

- `CandidateCareerInsightsService.java`
- `CandidateDiscoveryService.java`
- `CandidateJobMatchingService.java`
- `CareerIntelligenceService.java`
- `CompanyRecommendationService.java`
- `ExplainableMatchScoringService.java`
- `HiringActionRecommendationService.java`
- `InterviewPrepRecommendationService.java`
- `JobRecommendationService.java`
- `PeopleRecommendationService.java`
- `RecommendationActivitySignalService.java`
- `RecommendationBackgroundTaskService.java`
- `RecommendationCacheService.java`
- `RecommendationConfigService.java`
- `RecommendationDataRetentionService.java`
- `RecommendationDiversityFreshnessService.java`
- `RecommendationEventUpdateService.java`
- `RecommendationExperimentService.java`
- `RecommendationExplainabilityService.java`
- `RecommendationFeedbackService.java`
- `RecommendationGovernanceService.java`
- `RecommendationHistoryService.java`
- `RecommendationIntegrationService.java`
- `RecommendationPersistenceService.java`
- `RecommendationPreferenceService.java`
- `RecommendationQualityAnalyticsService.java`
- `RecommendationResilienceService.java`
- `RecommendationTrackingService.java`
- `SimilarCandidateService.java`
- `SimilarJobRecommendationService.java`

### Persistence types

- `CandidateJobMatchRepository.java`
- `ExperimentAssignmentRepository.java`
- `ExperimentAuditLogRepository.java`
- `ExperimentExposureRepository.java`
- `ExperimentVariantRepository.java`
- `RecommendationActivityRepository.java`
- `RecommendationBackgroundTaskRepository.java`
- `RecommendationConfigRepository.java`
- `RecommendationEvaluationRunEntity.java`
- `RecommendationEvaluationRunRepository.java`
- `RecommendationExperimentRepository.java`
- `RecommendationFairnessAssessmentEntity.java`
- `RecommendationFairnessAssessmentRepository.java`
- `RecommendationFeedbackRepository.java`
- `RecommendationGovernanceAuditEntity.java`
- `RecommendationGovernanceAuditRepository.java`
- `RecommendationGovernanceFindingEntity.java`
- `RecommendationGovernanceFindingRepository.java`
- `RecommendationHistoryRepository.java`
- `RecommendationImpressionRepository.java`
- `RecommendationMetricSnapshotRepository.java`
- `RecruiterTaskRepository.java`
- `UserInterestDimensionRepository.java`
- `UserInterestProfileRepository.java`
- `UserLearningObjectiveRepository.java`
- `UserRecommendationPreferenceRepository.java`
- `UserSavedJobRepository.java`

## Tests

80 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/recommendation/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as RecommendationRankingController
    participant Guard as Validation and authorization
    participant UseCase as RecommendationQualityAnalyticsServiceImpl
    participant Store as RecommendationMetricSnapshotRepository
    participant DB as Database/read model
    participant Hook as Optional integration boundary

    Caller->>Entry: Send feature command or query
    Entry->>Guard: Validate input, identity, role, tenant, and state
    Guard-->>Entry: Allow or reject
    Entry->>UseCase: Invoke domain operation
    UseCase->>Store: Load state and enforce ownership/version rules
    Store->>DB: Read or persist the operation
    DB-->>Store: Persisted result
    Store-->>UseCase: Domain state
    opt Hook is configured for this workflow
      UseCase->>Hook: Publish/call with correlation and idempotency context
      Hook-->>UseCase: Accepted, rejected, or retryable result
    end
    UseCase-->>Entry: Result or domain error
    Entry-->>Caller: Stable response DTO/status
```

**Source path:** `src/main/java/com/hyrrapp/modules/recommendation/`. Primary classes: `RecommendationRankingController`, `RecommendationQualityAnalyticsServiceImpl`, `RecommendationMetricSnapshotRepository`, and `RecommendationMetricSnapshot`.

### Handoffs

  - `RecommendationFeedbackServiceImpl.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

