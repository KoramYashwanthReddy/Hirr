# External integrations audit

**Capability:** `integration`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/integration/`  
**Feature documentation:** [Overview](../../features/integration/overview.md) | [Flow](../../features/integration/flow.md) | [Backend](../../features/integration/backend.md) | [UI](../../features/integration/ui.md) | [Contracts/security/data](../../features/integration/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/integration/` contains **418 Java files**. Source presence is not runtime activation. Matching local core test files: **75**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Tenant authorizes a provider and syncs records.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as IntegrationOAuthController
    participant Guard as Validation and access policy
    participant Logic as IntegrationOAuthServiceImpl
    participant Store as IntegrationOAuthTransactionRepository
    participant DB as Database or read model
    participant Hook as Optional configured integration/event

    Caller->>UI: Start feature action
    UI->>Client: Submit command or query
    Client->>Entry: Send request with identity/correlation context
    Entry->>Guard: Validate input, identity, tenant, permission, and state
    alt Invalid request or denied caller
        Guard-->>Entry: Reject before protected operation
        Entry-->>Client: Safe error response
        Client-->>UI: Show validation/access outcome
    else Request is accepted
        Guard-->>Entry: Allow operation
        Entry->>Logic: Invoke feature rule
        Logic->>Store: Read or persist feature state
        Store->>DB: Execute repository operation
        DB-->>Store: Persisted state or conflict
        Store-->>Logic: Return domain records
        opt Side effect configured for this operation
            Logic->>Hook: Dispatch provider/event with correlation
            Hook-->>Logic: Accepted, failed, or retryable outcome
        end
        Logic-->>Entry: Domain result and durable status
        Entry-->>Client: Response DTO or operation status
        Client-->>UI: Render result and next permitted action
    end
````

### UI paths listed by the feature guide

- `frontend/app/integrations/index.html`
- `frontend/app/integrations/ui/integration-design-system.css`
- `frontend/app/integrations/ui/integration-components.js`
- `frontend/app/integrations/script.js`
- `frontend/app/integrations/readiness/style.css`
- `frontend/app/integrations/readiness/script.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/integration/adapter/http/AdapterHttpClientTest.java`
- `src/test/java/com/hyrrapp/modules/integration/adapter/providers/GreenhouseAtsAdapterTest.java`
- `src/test/java/com/hyrrapp/modules/integration/adapter/providers/OpenAiScreeningAdapterTest.java`
- `src/test/java/com/hyrrapp/modules/integration/adapter/providers/SlackAdapterTest.java`
- `src/test/java/com/hyrrapp/modules/integration/adapter/providers/SmtpRelayAdapterTest.java`
- `src/test/java/com/hyrrapp/modules/integration/adapter/registry/IntegrationAdapterRegistryTest.java`
- `src/test/java/com/hyrrapp/modules/integration/ai/OpenAiScreeningControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/alerts/IntegrationAlertControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/alerts/IntegrationAlertEvaluationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/alerts/IntegrationAlertNotificationDispatcherTest.java`
- `src/test/java/com/hyrrapp/modules/integration/alerts/IntegrationAlertServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/analytics/IntegrationAnalyticsControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/analytics/IntegrationAnalyticsServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/apikey/ApiKeyGeneratorTest.java`
- `src/test/java/com/hyrrapp/modules/integration/apikey/PlatformApiKeyControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/apikey/PlatformApiKeyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/consent/service/IntegrationConsentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/controller/IntegrationAdapterControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/controller/IntegrationCoreControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/controller/IntegrationReadinessControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/controller/IntegrationWizardControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/docs/IntegrationApiCatalogServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/docs/IntegrationApiExplorerServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/docs/IntegrationDeveloperPortalControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/docs/WebhookDeveloperDocServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/environment/IntegrationConfigPromotionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/environment/IntegrationConfigValidationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/integration/environment/IntegrationEnvironmentConfigServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/environment/IntegrationEnvironmentControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/environment/IntegrationEnvironmentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/environment/IntegrationPromotionControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/governance/IntegrationAuditIntegrityServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/governance/IntegrationCompliancePolicyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/governance/IntegrationGovernanceAuditServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/governance/IntegrationGovernanceControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/governance/IntegrationGovernanceReportingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/governance/IntegrationRetentionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/governance/IntegrationSecurityEventMonitoringServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/health/IntegrationHealthControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/health/IntegrationHealthServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/imports/RecruitmentImportServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/logs/IntegrationActivityExplorerControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/logs/IntegrationActivityExplorerServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/logs/IntegrationLogSanitizerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/Module32ExternalIntegrationsAndWebhooksIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/Module45EnterpriseIntegrationsIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/oauth/IntegrationOAuthControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/oauth/IntegrationOAuthServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/oauth/OAuthPkceHelperTest.java`
- `src/test/java/com/hyrrapp/modules/integration/oauth/OAuthProviderConfigRegistryTest.java`
- `src/test/java/com/hyrrapp/modules/integration/permission/controller/IntegrationPermissionControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/permission/security/IntegrationSecurityExpressionRootTest.java`
- `src/test/java/com/hyrrapp/modules/integration/resilience/IntegrationBulkheadServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/resilience/IntegrationCircuitBreakerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/resilience/OutboundNetworkSecurityServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/service/IntegrationAuthorizationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/service/IntegrationInstanceServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/service/IntegrationLifecycleEngineTest.java`
- `src/test/java/com/hyrrapp/modules/integration/service/IntegrationOwnershipServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/service/IntegrationProviderServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/service/IntegrationWizardServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/sync/service/SynchronizationServiceImplTest.java`
- `src/test/java/com/hyrrapp/modules/integration/vault/IntegrationCredentialVaultControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/integration/vault/IntegrationCredentialVaultServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/vault/VaultEncryptionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/versioning/IntegrationChangeApprovalControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/versioning/IntegrationChangeApprovalServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/versioning/IntegrationChangeImpactAnalysisServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/versioning/IntegrationRiskAssessmentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/versioning/IntegrationVersionComparisonServiceTest.java`
- `src/test/java/com/hyrrapp/modules/integration/versioning/IntegrationVersionControllerTest.java`
- `src/test/java/com/hyrrapp/modules/integration/versioning/IntegrationVersionManagementServiceTest.java`

### Filename-matched frontend test source files

- `frontend/tests/company-profile-integration.test.mjs`
- `frontend/tests/integration-adapter.test.mjs`
- `frontend/tests/integration-api-keys.test.mjs`
- `frontend/tests/integration-catalog.test.mjs`
- `frontend/tests/integration-consent.test.mjs`
- `frontend/tests/integration-delivery.test.mjs`
- `frontend/tests/integration-lifecycle.test.mjs`
- `frontend/tests/integration-oauth.test.mjs`
- `frontend/tests/integration-permission.test.mjs`
- `frontend/tests/integration-ui-components.test.mjs`
- `frontend/tests/integration-vault.test.mjs`
- `frontend/tests/integration-wizard.test.mjs`
- `frontend/tests/personal-profile-integration.test.mjs`
- `frontend/tests/recommendation-integration.test.mjs`

## Improved enterprise flow

**Target:** Encrypt and rotate credentials; least-privilege OAuth and SSRF-safe outbound calls; checkpoints/backfill/deduplication; provider contract tests; visible sync status and repair.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated External integrations command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned External integrations rules and idempotency]
    Rules --> DB[(Owned durable state + audit history)]
    Rules -. when needed .-> Outbox[Durable side-effect intent]
    Outbox --> Worker[Bounded retry / reconciliation]
    Worker --> Downstream[Authorized integrations / projections]
    DB --> Observe[Correlation, metrics, alerts and recovery]
    Worker --> Observe
    Observe --> UI
    DB --> UI
````

## Module-specific improvements to verify or implement

- Encrypt and rotate credentials; least-privilege OAuth and SSRF-safe outbound calls; checkpoints/backfill/deduplication; provider contract tests; visible sync status and repair.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
