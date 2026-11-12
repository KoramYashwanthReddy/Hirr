# Recruitment pipeline audit

**Capability:** `recruitment`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/recruitment/`  
**Feature documentation:** [Overview](../../features/recruitment/overview.md) | [Flow](../../features/recruitment/flow.md) | [Backend](../../features/recruitment/backend.md) | [UI](../../features/recruitment/ui.md) | [Contracts/security/data](../../features/recruitment/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/recruitment/` contains **378 Java files**. Source presence is not runtime activation. Matching local core test files: **31**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Team advances a candidate through configurable stages.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as RecruitmentAnalyticsController
    participant Guard as Validation and access policy
    participant Logic as RecruitmentAdvancedAnalyticsServiceImpl
    participant Store as RecruitmentAnalyticsDailyMetricRepository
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

- `frontend/app/user/recruitment-events/recruitment-events.js`
- `frontend/app/user/recruitment-events/recruitment-events.html`
- `frontend/app/user/recruitment-events/recruitment-events.css`
- `frontend/app/user/recruitment-events/recruitment-events.api.js`
- `frontend/app/company-owner/recruitment/talent-pool/talent-pool.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/recruitment/acceptance/RecruitmentSystemAcceptanceAndProductionReadinessAuditTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/analytics/EnterpriseRecruitmentAnalyticsSubscriptionTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/analytics/RecruitmentAnalyticsReportingAndReadModelTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/cache/RecruitmentCachingAndPerformanceTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/calibration/HiringCalibrationTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/CandidateScreeningAndQualificationEngineTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/compensation/SalaryTransparencyAndOfferComparisonWorkspaceTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/concurrency/RecruitmentConcurrencyIdempotencyAndDataIntegrityTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/consistency/RecruitmentDistributedConsistencyAndRecoveryTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/deployment/RecruitmentIndependentBuildDeploymentAndRollbackTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/event/RecruitmentEventConsumerIdempotencyTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/event/RecruitmentTransactionalOutboxPublishingTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/fairhiring/FairHiringModeAndBlindScreeningTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/governance/RecruitmentAuditPrivacyRetentionAndGovernanceTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/HiringDecisionAndApprovalWorkflowTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/integration/RecruitmentCrossServiceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/integration/RecruitmentIntegrationOutboxAndFailureRecoveryTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/JobOfferGenerationAndCompensationApprovalTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/jobs/RecruitmentNotificationBackgroundJobsAndRetryTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/lifecycle/RecruitmentLifecycleAndStateTransitionVerificationTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/Module39AdvancedRecruitmentWorkflowIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/observability/RecruitmentObservabilityAndOperationalReadinessTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/OfferDeliveryNegotiationAndAcceptanceTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/performance/RecruitmentPerformanceLoadAndScalabilityTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/PreHireVerificationAndHiringConfirmationTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/RecruitmentCommunicationManagementTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/RecruitmentDocumentAndEvidenceManagementTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/RecruitmentDomainIntegrityTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/RecruitmentWorkflowAndTaskAutomationTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/security/RecruitmentSecurityAndTenantIsolationVerificationTest.java`
- `src/test/java/com/hyrrapp/modules/recruitment/talentpool/RecruiterTalentPoolsTest.java`

### Filename-matched frontend test source files

- `frontend/tests/module26-applicant-pipeline.test.mjs`
- `frontend/tests/recruiter-referral-pipeline.test.mjs`
- `frontend/tests/recruitment-events.test.mjs`

## Improved enterprise flow

**Target:** Version stage policy; record actor/reason/history; protect concurrent transitions; implement approvals/bulk outcomes; use durable events and recover failed side effects.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Recruitment pipeline command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Recruitment pipeline rules and idempotency]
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

- Version stage policy; record actor/reason/history; protect concurrent transitions; implement approvals/bulk outcomes; use durable events and recover failed side effects.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
