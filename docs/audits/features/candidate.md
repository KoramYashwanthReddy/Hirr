# Candidate profile and experience audit

**Capability:** `candidate`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/candidate/`  
**Feature documentation:** [Overview](../../features/candidate/overview.md) | [Flow](../../features/candidate/flow.md) | [Backend](../../features/candidate/backend.md) | [UI](../../features/candidate/ui.md) | [Contracts/security/data](../../features/candidate/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/candidate/` contains **118 Java files**. Source presence is not runtime activation. Matching local core test files: **9**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Candidate creates profile, controls visibility and applies.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as CandidateProfileController
    participant Guard as Validation and access policy
    participant Logic as CandidateProfileServiceImpl
    participant Store as UserProfileRepository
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

- `frontend/app/user/candidate-profile.api.js`
- `frontend/app/user/view-profile/view-profile.js`
- `frontend/app/user/view-profile/view-profile.html`
- `frontend/app/user/view-profile/view-profile.css`
- `frontend/app/user/view-profile/view-profile.api.js`
- `frontend/app/user/user-profile/user-profile.api.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/candidate/analytics/CandidateCareerAnalyticsTest.java`
- `src/test/java/com/hyrrapp/modules/candidate/CandidateIdentityProfileAndRecruitmentRecordTest.java`
- `src/test/java/com/hyrrapp/modules/candidate/CandidateProfileAndResumeManagementIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/candidate/interviewprep/CandidateInterviewPrepTest.java`
- `src/test/java/com/hyrrapp/modules/candidate/Module47DocumentStorageAndResumeSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/candidate/passport/CareerPassportAndReusableApplicationKitTest.java`
- `src/test/java/com/hyrrapp/modules/candidate/planner/CandidateApplicationPlannerTest.java`
- `src/test/java/com/hyrrapp/modules/candidate/service/CandidateResumeIngestionSecurityTest.java`
- `src/test/java/com/hyrrapp/modules/candidate/service/ResumeDocumentValidatorTest.java`

### Filename-matched frontend test source files

- `frontend/tests/candidate-credits-wallet.test.mjs`
- `frontend/tests/candidate-discovery.test.mjs`
- `frontend/tests/candidate-job-matching.test.mjs`
- `frontend/tests/company-profile-integration.test.mjs`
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

**Target:** Provide resumable onboarding; explicit visibility/consent; safe document upload/version/delete; accurate completeness and persisted states; export and account-deletion propagation.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Candidate profile and experience command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Candidate profile and experience rules and idempotency]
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

- Provide resumable onboarding; explicit visibility/consent; safe document upload/version/delete; accurate completeness and persisted states; export and account-deletion propagation.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
