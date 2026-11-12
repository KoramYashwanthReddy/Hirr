# Candidate applications audit

**Capability:** `application`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/application/`  
**Feature documentation:** [Overview](../../features/application/overview.md) | [Flow](../../features/application/flow.md) | [Backend](../../features/application/backend.md) | [UI](../../features/application/ui.md) | [Contracts/security/data](../../features/application/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/application/` contains **104 Java files**. Source presence is not runtime activation. Matching local core test files: **20**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Candidate submits and tracks a job application.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as JobApplicationController
    participant Guard as Validation and access policy
    participant Logic as JobApplicationServiceImpl
    participant Store as JobApplicationRepository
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

- `frontend/app/user/applications/applications.js`
- `frontend/app/user/applications/index.html`
- `frontend/app/user/applications/applications.html`
- `frontend/app/user/applications/applications.css`
- `frontend/app/user/applications/applications.api.js`
- `frontend/app/user/applications/application-detail.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/application/ApplicationLedgerDataGovernanceTest.java`
- `src/test/java/com/hyrrapp/modules/application/ApplicationLifecycleAndStateTransitionTest.java`
- `src/test/java/com/hyrrapp/modules/application/ApplicationSubmissionAndDuplicatePolicyTest.java`
- `src/test/java/com/hyrrapp/modules/application/AtsAndRecruitmentPipelineManagementTest.java`
- `src/test/java/com/hyrrapp/modules/application/CandidateCollaborativePipelineAndSubscriptionTest.java`
- `src/test/java/com/hyrrapp/modules/application/controller/AdminJobApplicationControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/controller/ApplicationPipelineControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/controller/JobApplicationControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/controller/RecruiterApplicationAuthorizationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/controller/RecruiterRouteAuthorizationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/JobApplicationLedgerPostgresIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/JobApplicationLifecycleIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/mapper/ApplicationStatusHistoryMapperTest.java`
- `src/test/java/com/hyrrapp/modules/application/mapper/JobApplicationMapperTest.java`
- `src/test/java/com/hyrrapp/modules/application/Module25JobApplicationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/Module26ApplicantPipelineIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/RecruitmentPipelineIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/application/service/ApplicationPipelineServiceTest.java`
- `src/test/java/com/hyrrapp/modules/application/service/JobApplicationServiceTest.java`
- `src/test/java/com/hyrrapp/modules/application/transparency/ApplicationTransparencyAndResponseCommitmentsTest.java`

### Filename-matched frontend test source files

- `frontend/tests/module25-job-application.test.mjs`
- `frontend/tests/module26-applicant-pipeline.test.mjs`
- `frontend/tests/recruiter-referral-pipeline.test.mjs`
- `frontend/tests/referral-application-linking.test.mjs`

## Improved enterprise flow

**Target:** Enforce eligibility/consent/duplicate policy atomically; stable idempotency and concurrent transitions; explicit candidate-visible statuses; durable event intent and retry-safe notifications.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Candidate applications command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Candidate applications rules and idempotency]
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

- Enforce eligibility/consent/duplicate policy atomically; stable idempotency and concurrent transitions; explicit candidate-visible statuses; durable event intent and retry-safe notifications.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
