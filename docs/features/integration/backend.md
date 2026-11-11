# Integration backend

## Implementation inventory

The core package contains **407 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `ImportHistoryController.java`
- `InboundWebhookController.java`
- `IntegrationAdapterController.java`
- `IntegrationAlertController.java`
- `IntegrationAnalyticsController.java`
- `IntegrationCatalogController.java`
- `IntegrationChangeApprovalController.java`
- `IntegrationCommunicationController.java`
- `IntegrationConsentController.java`
- `IntegrationCoreController.java`
- `IntegrationCredentialVaultController.java`
- `IntegrationDeveloperPortalController.java`
- `IntegrationEnvironmentConfigController.java`
- `IntegrationEnvironmentController.java`
- `IntegrationGovernanceController.java`
- `IntegrationHealthController.java`
- `IntegrationOAuthController.java`
- `IntegrationPermissionController.java`
- `IntegrationPromotionController.java`
- `IntegrationReadinessController.java`
- `IntegrationResilienceController.java`
- `IntegrationVersionController.java`
- `IntegrationWizardController.java`
- `OpenAiScreeningController.java`
- `PlatformApiKeyController.java`
- `SlackProductivityController.java`
- `SynchronizationController.java`

### Service and use-case types

- `InboundWebhookService.java`
- `InboundWebhookVerificationService.java`
- `IntegrationAlertEvaluationService.java`
- `IntegrationAlertService.java`
- `IntegrationAnalyticsService.java`
- `IntegrationApiCatalogService.java`
- `IntegrationApiExplorerService.java`
- `IntegrationAuditIntegrityService.java`
- `IntegrationAuthorizationService.java`
- `IntegrationBulkheadService.java`
- `IntegrationChangeApprovalService.java`
- `IntegrationChangeImpactAnalysisService.java`
- `IntegrationCompliancePolicyService.java`
- `IntegrationConfigAuditService.java`
- `IntegrationConfigComparisonService.java`
- `IntegrationConfigPromotionService.java`
- `IntegrationConsentService.java`
- `IntegrationCredentialVaultService.java`
- `IntegrationDeliveryService.java`
- `IntegrationEnvironmentConfigService.java`
- `IntegrationEnvironmentHealthService.java`
- `IntegrationEnvironmentService.java`
- `IntegrationGovernanceAuditService.java`
- `IntegrationGovernanceReportingService.java`
- `IntegrationHealthService.java`
- `IntegrationInstanceService.java`
- `IntegrationOAuthService.java`
- `IntegrationOwnershipService.java`
- `IntegrationProviderService.java`
- `IntegrationReadinessService.java`

### Persistence types

- `ExternalResourceMappingRepository.java`
- `ImportItemRepository.java`
- `InboundWebhookEventRepository.java`
- `IntegrationActivityLogRepository.java`
- `IntegrationAlertIncidentRepository.java`
- `IntegrationAlertNotificationLogRepository.java`
- `IntegrationAlertRuleRepository.java`
- `IntegrationAuditRunRepository.java`
- `IntegrationCompliancePolicyRepository.java`
- `IntegrationConfigApprovalRepository.java`
- `IntegrationConfigAuditRecordRepository.java`
- `IntegrationConfigPromotionRecordRepository.java`
- `IntegrationConfigValidationRecordRepository.java`
- `IntegrationConsentHistoryRepository.java`
- `IntegrationConsentRepository.java`
- `IntegrationCredentialRepository.java`
- `IntegrationDeliveryRepository.java`
- `IntegrationEnvironmentConfigRepository.java`
- `IntegrationEnvironmentRepository.java`
- `IntegrationExternalAccountRepository.java`
- `IntegrationGovernanceAuditLogRepository.java`
- `IntegrationInstanceRepository.java`
- `IntegrationIntegrityVerificationRunRepository.java`
- `IntegrationOAuthTransactionRepository.java`
- `IntegrationProviderRepository.java`
- `IntegrationRetentionExecutionRepository.java`
- `IntegrationWizardSessionRepository.java`
- `PlatformApiKeyRepository.java`
- `SynchronizationCheckpointRepository.java`
- `SynchronizationRunRepository.java`

## Tests

72 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/integration/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as IntegrationOAuthController
    participant Guard as Validation and authorization
    participant UseCase as IntegrationOAuthServiceImpl
    participant Store as IntegrationOAuthTransactionRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/integration/`. Primary classes: `IntegrationOAuthController`, `IntegrationOAuthServiceImpl`, `IntegrationOAuthTransactionRepository`, and `IntegrationOAuthTransaction`.

### Handoffs

  - `IntegrationReadinessServiceImpl.java`
  - `SmtpRelayAdapter.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

## Integration execution paths

### OAuth connection

`IntegrationOAuthController` delegates to `IntegrationOAuthServiceImpl`. The service validates the authenticated principal and provider configuration, creates an expiring OAuth transaction, generates PKCE material when supported, and returns an authorization URL. The callback must match the stored state and tenant before `OAuthTokenExchangeClient` exchanges the code. The service stores tokens through `IntegrationCredentialVaultServiceImpl`, then records the external account/instance and safe audit metadata.

### Synchronization and import

`SynchronizationServiceImpl` authorizes access to the integration instance and checks that the requested operation is supported by its adapter. It returns an existing active run for duplicate starts, otherwise saves a queued run with correlation context and dispatches the worker after commit. The worker fetches provider pages through `IntegrationAdapterRegistry`; import code validates and maps records, records per-item conflicts, and advances durable run/checkpoint state only after work is committed.

### Inbound webhooks

The inbound webhook controller resolves the configured endpoint/provider. `InboundWebhookVerificationServiceImpl` verifies provider authentication and replay controls before accepted events are handed to the relevant domain. A duplicate event must not repeat a domain side effect.

### Operational outcomes

OAuth denial/expiry, provider rate limits, malformed records, sync conflicts, webhook signature failures, and provider outages should produce a durable, redacted status with a correlation identifier. Recoverable syncs can be retried from their recorded state; credentials and raw signatures must not appear in responses or logs.

