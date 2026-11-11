# Superadmin backend

## Implementation inventory

The core package contains **196 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `ApiDocsController.java`
- `ApiIntegrationsController.java`
- `CanonicalAuditController.java`
- `CanonicalPlatformGovernanceController.java`
- `ControlledPlanPublishingController.java`
- `SuperAdminBillingController.java`
- `SuperAdminController.java`
- `SuperAdminMigrationRecoveryController.java`
- `SuperAdminModerationController.java`
- `SuperAdminObservabilityAndResilienceController.java`
- `SuperAdminOperationsController.java`
- `SuperAdminOutboxController.java`
- `SuperAdminRetentionAnalyticsController.java`
- `SuperAdminRevenueAnalyticsController.java`
- `SuperAdminSagaController.java`
- `SuperAdminSubscriptionOperationsController.java`
- `SystemHealthAdminController.java`

### Service and use-case types

- `AdminIncidentService.java`
- `ApiDocsService.java`
- `ApiIntegrationsService.java`
- `AuditIntegrityAndComplianceService.java`
- `EmailTemplateService.java`
- `PlatformConfigurationGovernanceService.java`
- `PlatformGovernanceService.java`
- `SuperAdminAnalyticsService.java`
- `SuperAdminAuditLogService.java`
- `SuperAdminCompanyService.java`
- `SuperAdminDiagnosticsService.java`
- `SuperAdminJobService.java`
- `SuperAdminModerationService.java`
- `SuperAdminOperationsService.java`
- `SuperAdminService.java`
- `SuperAdminSettingsService.java`
- `SystemHealthAdminService.java`

### Persistence types

- `AdminIncidentEntity.java`
- `AdminIncidentRepository.java`
- `AdminIncidentTimelineEntity.java`
- `AdminIncidentTimelineRepository.java`
- `ApiIntegrationConfigRepository.java`
- `CompanyRepository.java`
- `EmailTemplateRepository.java`
- `GeneratedReportRepository.java`
- `IntegrationLogRepository.java`
- `JobPostingRepository.java`
- `ModerationReportRepository.java`
- `ModerationSettingsRepository.java`
- `PlatformAssetRepository.java`
- `PlatformConfigurationChangeEntity.java`
- `PlatformConfigurationChangeRepository.java`
- `PlatformOperationRepository.java`
- `PlatformResetRequestRepository.java`
- `SuperAdminAuditLogRepository.java`
- `SuperAdminSettingRepository.java`
- `WebhookConfigRepository.java`

## Tests

6 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/superadmin/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as ApiDocsController
    participant Guard as Validation and authorization
    participant UseCase as SuperAdminOperationsServiceImpl
    participant Store as AdminIncidentRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/superadmin/`. Primary classes: `ApiDocsController`, `SuperAdminOperationsServiceImpl`, `AdminIncidentRepository`, and `AdminIncident`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

