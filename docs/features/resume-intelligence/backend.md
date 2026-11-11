# Resume intelligence backend

## Implementation inventory

The core package contains **389 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `CandidateProfileEnrichmentController.java`
- `CandidateResumeIntelligenceController.java`
- `ResumeDuplicateDetectionController.java`
- `ResumeIntelligenceAdminController.java`
- `ResumeJobAlignmentController.java`
- `ResumeParsingQuotaController.java`
- `ResumeProcessingMonitoringController.java`
- `ResumeReviewController.java`
- `ResumeVersionComparisonController.java`

### Service and use-case types

- `CandidateProfileEnrichmentService.java`
- `CandidateRecordReconciliationService.java`
- `CandidateResumeIntelligenceService.java`
- `DocumentTextExtractionService.java`
- `ResumeContactExtractionService.java`
- `ResumeDuplicateDetectionService.java`
- `ResumeEmploymentTimelineService.java`
- `ResumeExperienceExtractionService.java`
- `ResumeExtractionProvenanceService.java`
- `ResumeExtractionStagingService.java`
- `ResumeFingerprintService.java`
- `ResumeFormatCompatibilityService.java`
- `ResumeIntelligenceReadinessService.java`
- `ResumeJobAlignmentService.java`
- `ResumeParsingQuotaService.java`
- `ResumeProcessingJobService.java`
- `ResumeProcessingMonitoringService.java`
- `ResumeProcessingQueueService.java`
- `ResumeQualificationsExtractionService.java`
- `ResumeQualityAssessmentService.java`
- `ResumeSectionRecognitionService.java`
- `ResumeSkillCanonicalizationService.java`
- `ResumeVersionComparisonService.java`
- `ResumeVersionService.java`
- `TaxonomyAdministrationService.java`

### Persistence types

- `CandidateReconciliationAuditEntity.java`
- `CandidateReconciliationAuditRepository.java`
- `DuplicateDetectionCaseEntity.java`
- `DuplicateDetectionCaseRepository.java`
- `ProfileEnrichmentAuditEventEntity.java`
- `ProfileEnrichmentAuditEventRepository.java`
- `ProfileEnrichmentConflictEntity.java`
- `ProfileEnrichmentConflictRepository.java`
- `ProfileEnrichmentFieldChangeEntity.java`
- `ProfileEnrichmentFieldChangeRepository.java`
- `ProfileEnrichmentOperationEntity.java`
- `ProfileEnrichmentOperationRepository.java`
- `ResumeContactExtractionEntity.java`
- `ResumeContactExtractionRepository.java`
- `ResumeEmploymentTimelineEntity.java`
- `ResumeEmploymentTimelineRepository.java`
- `ResumeExperienceExtractionEntity.java`
- `ResumeExperienceExtractionRepository.java`
- `ResumeExtractionProvenanceEntity.java`
- `ResumeExtractionProvenanceRepository.java`
- `ResumeExtractionResultEntity.java`
- `ResumeExtractionResultRepository.java`
- `ResumeExtractionStagingEntity.java`
- `ResumeExtractionStagingRepository.java`
- `ResumeLayoutAdaptationEntity.java`
- `ResumeLayoutAdaptationRepository.java`
- `ResumeParsingQuotaAuditEventEntity.java`
- `ResumeParsingQuotaAuditEventRepository.java`
- `ResumeParsingQuotaLedgerEntity.java`
- `ResumeParsingQuotaLedgerRepository.java`

## Tests

44 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/resumeintelligence/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as ResumeJobAlignmentController
    participant Guard as Validation and authorization
    participant UseCase as ResumeJobAlignmentServiceImpl
    participant Store as ResumeContactExtractionRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/resumeintelligence/`. Primary classes: `ResumeJobAlignmentController`, `ResumeJobAlignmentServiceImpl`, `ResumeContactExtractionRepository`, and `ResumeContactExtraction`.

### Handoffs

  - `ResumeIntelligenceReadinessServiceImpl.java`
  - `ResumeProcessingOrchestratorImpl.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

