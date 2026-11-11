# Recruitment backend

## Implementation inventory

The core package contains **378 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `CandidateCommunicationController.java`
- `CandidateOfferController.java`
- `CandidatePreHireController.java`
- `FairHiringController.java`
- `HiringCalibrationController.java`
- `HiringCollaborationController.java`
- `JobOfferController.java`
- `RecruiterCommunicationController.java`
- `RecruiterOfferDeliveryController.java`
- `RecruiterPreHireVerificationController.java`
- `RecruiterTalentPoolController.java`
- `RecruitmentAnalyticsController.java`
- `RecruitmentAuditAndGovernanceController.java`
- `RecruitmentConsistencyOperationsController.java`
- `RecruitmentConsumerOperationsController.java`
- `RecruitmentDocumentController.java`
- `RecruitmentJobOperationsController.java`
- `RecruitmentTaskController.java`
- `RecruitmentWorkflowController.java`
- `SalaryComparisonController.java`
- `ScreeningWorkflowController.java`

### Service and use-case types

- `FairHiringService.java`
- `HiringCalibrationService.java`
- `HiringCollaborationService.java`
- `JobOfferService.java`
- `OfferDeliveryAndNegotiationService.java`
- `PreHireVerificationAndConfirmationService.java`
- `RecruiterTalentPoolService.java`
- `RecruitmentAdvancedAnalyticsService.java`
- `RecruitmentAuditLogService.java`
- `RecruitmentCacheKeyService.java`
- `RecruitmentCacheService.java`
- `RecruitmentCommunicationService.java`
- `RecruitmentDistributedConsistencyService.java`
- `RecruitmentDocumentService.java`
- `RecruitmentNotificationService.java`
- `RecruitmentPrivacyAndRetentionService.java`
- `RecruitmentTaskService.java`
- `RecruitmentWorkflowAutomationService.java`
- `SalaryComparisonService.java`
- `ScreeningWorkflowService.java`

### Persistence types

- `ApplicationDocumentRepository.java`
- `ApplicationScreeningAssessmentRepository.java`
- `ApplicationScreeningItemAssessmentRepository.java`
- `CalibrationActionItemRepository.java`
- `CalibrationConsensusHistoryRepository.java`
- `CalibrationDiscussionCommentRepository.java`
- `CalibrationDiscussionTopicRepository.java`
- `CandidateSavedComparisonRepository.java`
- `FairHiringAuditLogRepository.java`
- `FairHiringConfigurationRepository.java`
- `FairHiringRevealEventRepository.java`
- `FinalHiringConfirmationRepository.java`
- `HiringCalibrationWorkspaceRepository.java`
- `HiringDecisionActionRepository.java`
- `HiringDecisionRepository.java`
- `JobOfferActionRepository.java`
- `JobOfferRepository.java`
- `JobScreeningCriteriaRepository.java`
- `JobScreeningCriterionItemRepository.java`
- `OfferDeliveryAttemptRepository.java`
- `OfferNegotiationRepository.java`
- `PreHireEvidenceSubmissionRepository.java`
- `PreHireRequirementTemplateRepository.java`
- `PreHireVerificationCaseRepository.java`
- `PreHireWorkflowRepository.java`
- `RecruiterCandidateNoteRepository.java`
- `RecruitmentAnalyticsDailyMetricRepository.java`
- `RecruitmentAuditLogRepository.java`
- `RecruitmentCommunicationDeliveryAttemptRepository.java`
- `RecruitmentCommunicationRepository.java`

## Tests

31 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/recruitment/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as RecruitmentAnalyticsController
    participant Guard as Validation and authorization
    participant UseCase as RecruitmentAdvancedAnalyticsServiceImpl
    participant Store as RecruitmentAnalyticsDailyMetricRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/recruitment/`. Primary classes: `RecruitmentAnalyticsController`, `RecruitmentAdvancedAnalyticsServiceImpl`, `RecruitmentAnalyticsDailyMetricRepository`, and `RecruitmentAnalyticsDailyMetric`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

