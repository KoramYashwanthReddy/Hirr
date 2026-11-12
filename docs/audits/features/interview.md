# Interview scheduling audit

**Capability:** `interview`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/interview/`  
**Feature documentation:** [Overview](../../features/interview/overview.md) | [Flow](../../features/interview/flow.md) | [Backend](../../features/interview/backend.md) | [UI](../../features/interview/ui.md) | [Contracts/security/data](../../features/interview/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/interview/` contains **74 Java files**. Source presence is not runtime activation. Matching local core test files: **8**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Recruiter schedules candidate and interview panel.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as InterviewSchedulingController
    participant Guard as Validation and access policy
    participant Logic as InterviewSchedulingServiceImpl
    participant Store as InterviewRepository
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

- `frontend/app/user/interviews/interviews.js`
- `frontend/app/user/interviews/interviews.html`
- `frontend/app/user/interviews/interviews.css`
- `frontend/app/user/interviews/interviews.api.js`
- `frontend/app/user/interviews/index.html`
- `frontend/app/company-admin/interviews/interviews.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/interview/controller/InterviewControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/interview/InterviewPlanningAndInterviewerAssignmentTest.java`
- `src/test/java/com/hyrrapp/modules/interview/InterviewSchedulingAndCommunicationSubscriptionTest.java`
- `src/test/java/com/hyrrapp/modules/interview/InterviewSchedulingAvailabilityAndConflictDetectionTest.java`
- `src/test/java/com/hyrrapp/modules/interview/mapper/InterviewMapperTest.java`
- `src/test/java/com/hyrrapp/modules/interview/mapper/InterviewStatusHistoryMapperTest.java`
- `src/test/java/com/hyrrapp/modules/interview/RecruiterInterviewWorkflowIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/interview/service/InterviewServiceTest.java`

### Filename-matched frontend test source files

- `frontend/tests/interview-prep-recommendations.test.mjs`
- `frontend/tests/interviewer-dashboard.test.mjs`
- `frontend/tests/interviewer-workspace.test.mjs`
- `frontend/tests/module40-admin-owner-interviewer-search-ux.test.mjs`
- `frontend/tests/module52-interview-prep.test.mjs`
- `frontend/tests/referral-interview-rewards.test.mjs`

## Improved enterprise flow

**Target:** Handle timezone/DST, conflict, reschedule/cancel, accommodation and provider outage; ensure only assigned people see candidate details; reconcile external calendar state.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Interview scheduling command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Interview scheduling rules and idempotency]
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

- Handle timezone/DST, conflict, reschedule/cancel, accommodation and provider outage; ensure only assigned people see candidate details; reconcile external calendar state.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
