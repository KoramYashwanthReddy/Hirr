# Jobs backend

## Implementation inventory

The core package contains **239 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `AdminJobController.java`
- `AdminModerationController.java`
- `AdminPosterVerificationController.java`
- `AdminTaxonomyController.java`
- `BulkJobController.java`
- `CandidateJobFormController.java`
- `DynamicJobFormController.java`
- `EmployerVerificationController.java`
- `IndividualPosterController.java`
- `JobCollectionController.java`
- `JobFeedbackController.java`
- `JobFraudReportController.java`
- `JobManagementController.java`
- `JobPromotionController.java`
- `JobPublicViewController.java`
- `JobSeoController.java`
- `JobStarController.java`
- `JobSyndicationController.java`
- `ReferenceDataController.java`
- `SuperAdminJobController.java`

### Service and use-case types

- `AdminJobService.java`
- `BackgroundJobSchedulerService.java`
- `BulkJobService.java`
- `DynamicJobFormService.java`
- `EmployerVerificationService.java`
- `IndividualPosterEligibilityService.java`
- `JobAuditRetentionService.java`
- `JobAuditService.java`
- `JobAuthorizationService.java`
- `JobCollectionService.java`
- `JobDetailsService.java`
- `JobDuplicateDetectionService.java`
- `JobEntitlementService.java`
- `JobFeedbackService.java`
- `JobFraudReportingService.java`
- `JobManagementService.java`
- `JobModerationService.java`
- `JobPromotionService.java`
- `JobRiskAssessmentService.java`
- `JobSeoService.java`
- `JobSlugService.java`
- `JobStarService.java`
- `JobSyndicationService.java`
- `JobTaxonomyService.java`
- `TaxonomyValidationService.java`

### Persistence types

- `BackgroundJobDefinitionEntity.java`
- `BackgroundJobDefinitionRepository.java`
- `BackgroundJobEntity.java`
- `BackgroundJobExecutionEntity.java`
- `BackgroundJobExecutionRepository.java`
- `BackgroundJobRepository.java`
- `BulkJobBatchRepository.java`
- `BulkJobRowResultRepository.java`
- `JobPostingRepository.java`
- `IndividualPosterVerificationRepository.java`
- `JobCategoryEntity.java`
- `JobCategoryRepository.java`
- `JobCollectionItemRepository.java`
- `JobCollectionRepository.java`
- `JobFeedbackRepository.java`
- `JobFormRepository.java`
- `JobFormVersionRepository.java`
- `JobFraudReportRepository.java`
- `JobPostingQuotaRepository.java`
- `JobPromotionRepository.java`
- `JobQuotaUsageLedgerRepository.java`
- `JobRiskAssessmentRepository.java`
- `JobStarRepository.java`
- `JobSyndicationPublicationRepository.java`
- `LocationReferenceRepository.java`
- `SkillAliasRepository.java`

## Tests

32 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/jobs/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as JobManagementController
    participant Guard as Validation and authorization
    participant UseCase as JobManagementServiceImpl
    participant Store as JobPostingRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/jobs/`. Primary classes: `JobManagementController`, `JobManagementServiceImpl`, `JobPostingRepository`, and `JobPosting`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

## Audit retention reads

Audit retention obtains the oldest timestamp and purgeable count with aggregate queries. Purge selection is timestamp ordered, excludes protected categories in SQL, and loads at most 500 records per invocation before batch deletion.

