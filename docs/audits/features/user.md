# User profile and account settings audit

**Capability:** `user`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/user/`  
**Feature documentation:** [Overview](../../features/user/overview.md) | [Flow](../../features/user/flow.md) | [Backend](../../features/user/backend.md) | [UI](../../features/user/ui.md) | [Contracts/security/data](../../features/user/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/user/` contains **159 Java files**. Source presence is not runtime activation. Matching local core test files: **8**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** User views or edits account/profile state.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as AdminAuditLogController
    participant Guard as Validation and access policy
    participant Logic as UserDataLifecycleServiceImpl
    participant Store as JobAlertDeliveryRepository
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

- `frontend/app/user/workflows/style.css`
- `frontend/app/user/workflows/script.js`
- `frontend/app/user/workflows/index.html`
- `frontend/app/user/workflows/api.js`
- `frontend/app/user/webhooks/style.css`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/user/controller/AdminProfileGovernanceSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/user/controller/AdminUserControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/user/controller/OnboardingControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/user/controller/UserControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/user/controller/UserProfileFollowIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/user/service/OnboardingServiceTest.java`
- `src/test/java/com/hyrrapp/modules/user/service/ProfileCompletionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/user/service/UserServiceTest.java`

### Filename-matched frontend test source files

- `frontend/tests/candidate-credits-wallet.test.mjs`
- `frontend/tests/candidate-discovery.test.mjs`
- `frontend/tests/candidate-job-matching.test.mjs`
- `frontend/tests/company-profile-integration.test.mjs`
- `frontend/tests/job-seeker-discovery-feed.test.mjs`
- `frontend/tests/module38-candidate-search-ux.test.mjs`
- `frontend/tests/module51-candidate-planner.test.mjs`
- `frontend/tests/module69-cross-profile.test.mjs`
- `frontend/tests/personal-profile-integration.test.mjs`
- `frontend/tests/profile-enrichment-workflow.test.mjs`
- `frontend/tests/recruiter-candidate-discovery.test.mjs`
- `frontend/tests/recruiter-candidate-search.test.mjs`
- `frontend/tests/resume-intelligence-candidate.test.mjs`
- `frontend/tests/similar-candidates-and-pools.test.mjs`

## Improved enterprise flow

**Target:** Safe profile visibility; optimistic concurrency; session/privacy/export/delete controls; audit sensitive changes; consistent deactivation and dependent-data cleanup.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated User profile and account settings command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned User profile and account settings rules and idempotency]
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

- Safe profile visibility; optimistic concurrency; session/privacy/export/delete controls; audit sensitive changes; consistent deactivation and dependent-data cleanup.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
