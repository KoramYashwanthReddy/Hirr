# Company and tenant governance audit

**Capability:** `company`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/company/`  
**Feature documentation:** [Overview](../../features/company/overview.md) | [Flow](../../features/company/flow.md) | [Backend](../../features/company/backend.md) | [UI](../../features/company/ui.md) | [Contracts/security/data](../../features/company/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/company/` contains **399 Java files**. Source presence is not runtime activation. Matching local core test files: **73**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Company is registered, verified and staffed.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as CompanyRegistrationController
    participant Guard as Validation and access policy
    participant Logic as CompanyRegistrationService
    participant Store as CompanyRepository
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

- `frontend/app/company-owner/verification/verification.js`
- `frontend/app/user/view-company/view-company.js`
- `frontend/app/user/view-company/view-company.html`
- `frontend/app/user/view-company/view-company.css`
- `frontend/app/user/view-company/view-company.api.js`
- `frontend/app/user/view-company/tabs/life/life.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/company/AuthorizedRepresentativeVerificationTest.java`
- `src/test/java/com/hyrrapp/modules/company/BusinessAddressVerificationTest.java`
- `src/test/java/com/hyrrapp/modules/company/BusinessRegistrationDocumentVerificationTest.java`
- `src/test/java/com/hyrrapp/modules/company/CompanyAndTenantManagementIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/CompanyOnboardingE2ETest.java`
- `src/test/java/com/hyrrapp/modules/company/CompanyRegistrationFileUploadTest.java`
- `src/test/java/com/hyrrapp/modules/company/CompanyRegistrationWorkflowTest.java`
- `src/test/java/com/hyrrapp/modules/company/CompanyWorkflowEngineTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CanonicalCompanyProfileManagementTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyActiveContextManagementTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyBrandingAndMediaManagementTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyDuplicateControllerTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyOwnerAndAdminProfileIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyProfileFollowIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyRoleAuthorizationTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyVerificationArchitectureControllerTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyVerificationAuditIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyVerificationContractTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyVerificationNotificationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyVerificationRbacIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/CompanyWorkProfileManagementTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/DepartmentControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/PublicCompanyProfileAndCareersTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/PublicInvitationControllerTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/RecruiterHiringManagerInterviewerProfileIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/VerificationBulkActionControllerTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/VerificationSlaControllerTest.java`
- `src/test/java/com/hyrrapp/modules/company/controller/VerificationWorkflowApiControllerTest.java`
- `src/test/java/com/hyrrapp/modules/company/CorrectionAndResubmissionWorkflowTest.java`
- `src/test/java/com/hyrrapp/modules/company/DocumentLifecycleSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/company/DraftManagementAndResumeProgressTest.java`
- `src/test/java/com/hyrrapp/modules/company/e2e/CompanyVerificationE2ETest.java`
- `src/test/java/com/hyrrapp/modules/company/integration/CompanyVerificationCrossModuleIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/observability/VerificationObservabilityTest.java`
- `src/test/java/com/hyrrapp/modules/company/PostgresModule19BulkActionIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/PostgresModule20SlaIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/PostgresModule21DuplicateDetectionIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/PostgresModule21IntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/repository/ApiIdempotencyRecordCleanupRepositoryTest.java`
- `src/test/java/com/hyrrapp/modules/company/SecureCaseMessagingTest.java`
- `src/test/java/com/hyrrapp/modules/company/security/VerificationSecurityAndRetentionTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyAccessPolicyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyDocumentScopeTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyDuplicateDetectionEngineTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyFeatureGatingIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyInvitationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyOwnershipTransferAuthorizationTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyRolePermissionAuthorizationTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyVerificationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/CompanyVerificationStatusSynchronizationTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/DepartmentServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/DuplicateInvestigationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/IdempotencyServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/InvitationAutomationSchedulerTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/RiskEvaluationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/RoleActivationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/VerificationBackgroundJobServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/VerificationReportingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/VerificationStateMachineServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/VerificationWorkflowConfigServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/service/WorkflowApplicabilityEvaluatorTest.java`
- `src/test/java/com/hyrrapp/modules/company/TaxIdentificationVerificationTest.java`
- `src/test/java/com/hyrrapp/modules/company/TenantContextAndCrossServiceAuthorizationTest.java`
- `src/test/java/com/hyrrapp/modules/company/validation/AuthorizedRepresentativeValidationTest.java`
- `src/test/java/com/hyrrapp/modules/company/validation/BusinessAddressValidationTest.java`
- `src/test/java/com/hyrrapp/modules/company/validation/CompanyVerificationValidationTest.java`
- `src/test/java/com/hyrrapp/modules/company/validation/TaxIdentificationValidationTest.java`
- `src/test/java/com/hyrrapp/modules/company/VerificationBulkActionPolicyTest.java`
- `src/test/java/com/hyrrapp/modules/company/VerificationBulkActionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/company/VerificationDocumentSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/company/VerificationPersistenceRepositoryTest.java`
- `src/test/java/com/hyrrapp/modules/company/VerificationSlaCalculatorTest.java`
- `src/test/java/com/hyrrapp/modules/company/VerificationSlaServiceTest.java`

### Filename-matched frontend test source files

- `frontend/tests/company-admin-job-workspace.test.mjs`
- `frontend/tests/company-owner-job-workspace.test.mjs`
- `frontend/tests/company-profile-integration.test.mjs`
- `frontend/tests/company-recommendation-dashboard.test.mjs`
- `frontend/tests/company-referral-budget-analytics.test.mjs`
- `frontend/tests/recruiter-job-workspace.test.mjs`

## Improved enterprise flow

**Target:** Complete verification/correction/appeal lifecycle; safe evidence retention; invitation/role/offboarding revocation; ownership transfer controls; tenant isolation in every read/write/export.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Company and tenant governance command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Company and tenant governance rules and idempotency]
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

- Complete verification/correction/appeal lifecycle; safe evidence retention; invitation/role/offboarding revocation; ownership transfer controls; tenant isolation in every read/write/export.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
