# Search backend

## Implementation inventory

The core package contains **157 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `ApplicationSearchController.java`
- `CandidateSearchController.java`
- `GlobalSearchController.java`
- `InterviewSearchController.java`
- `JobSearchController.java`
- `SavedSearchController.java`
- `SearchAbuseProtectionController.java`
- `SearchDynamicFilterController.java`
- `SearchExportController.java`
- `SearchHighlightController.java`
- `SearchHistoryController.java`
- `SearchIndexFreshnessController.java`
- `SearchIntelligenceController.java`
- `SearchPerformanceProfilingController.java`
- `SearchPreferencesController.java`
- `SearchQualityMonitoringController.java`
- `SearchQueryBuilderController.java`
- `SearchRankingExperimentController.java`
- `SearchRankingExplainabilityController.java`
- `SearchReportController.java`
- `SearchSuggestionController.java`
- `SearchTemplateController.java`
- `SearchWorkspaceController.java`
- `SearchZeroResultRecoveryController.java`

### Service and use-case types

- `ApplicationSearchService.java`
- `CandidateSearchService.java`
- `GlobalSearchService.java`
- `InterviewSearchService.java`
- `JobSearchService.java`
- `LocalFileSystemSearchExportStorageService.java`
- `SavedSearchService.java`
- `SearchAbuseProtectionService.java`
- `SearchExportService.java`
- `SearchExportStorageService.java`
- `SearchHighlightService.java`
- `SearchHistoryService.java`
- `SearchIndexFreshnessService.java`
- `SearchPerformanceProfilingService.java`
- `SearchPreferencesService.java`
- `SearchQualityMonitoringService.java`
- `SearchRankingExperimentService.java`
- `SearchRankingExplainabilityService.java`
- `SearchSuggestionService.java`
- `SearchTemplateService.java`
- `SearchWorkspaceService.java`
- `SearchZeroResultRecoveryService.java`

### Persistence types

- `SavedSearchRepository.java`
- `SearchAlertDeliveryRepository.java`
- `SearchAlertExecutionHistoryRepository.java`
- `SearchExecutionHistoryRepository.java`
- `JobPostingRepository.java`
- `SearchExportJobRepository.java`
- `SearchRecoveryAuditRepository.java`
- `SearchReportRepository.java`
- `SearchTemplateRepository.java`
- `SearchWorkspaceCollectionItemRepository.java`
- `SearchWorkspaceCollectionRepository.java`
- `SearchWorkspaceResourcePreferenceRepository.java`
- `SearchWorkspaceUserSettingsRepository.java`
- `UserSearchHistoryRepository.java`
- `UserSearchPreferencesRepository.java`

## Tests

23 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/search/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as JobSearchController
    participant Guard as Validation and authorization
    participant UseCase as JobSearchServiceImpl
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

**Source path:** `src/main/java/com/hyrrapp/modules/search/`. Primary classes: `JobSearchController`, `JobSearchServiceImpl`, `JobPostingRepository`, and `JobPosting`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

## Bounded search reads

Core global search applies category predicates and fetch limits in repository queries, including eager loading of the related application/user records used in results. Billing search uses a joined subscription projection to avoid per-result plan and company lookups. The service-reactor local candidate projection engine filters, scores, orders, and pages candidates in PostgreSQL; OpenSearch remains profile/configuration dependent.

