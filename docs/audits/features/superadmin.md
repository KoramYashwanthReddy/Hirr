# Platform administration audit

**Capability:** `superadmin`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/superadmin/`  
**Feature documentation:** [Overview](../../features/superadmin/overview.md) | [Flow](../../features/superadmin/flow.md) | [Backend](../../features/superadmin/backend.md) | [UI](../../features/superadmin/ui.md) | [Contracts/security/data](../../features/superadmin/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/superadmin/` contains **196 Java files**. Source presence is not runtime activation. Matching local core test files: **6**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Privileged operator investigates or changes platform state.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as ApiDocsController
    participant Guard as Validation and access policy
    participant Logic as SuperAdminOperationsServiceImpl
    participant Store as AdminIncidentRepository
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

- `frontend/app/superadmin/index.html`
- `frontend/app/superadmin/workflow-automation/workflow-automation.js`
- `frontend/app/superadmin/workflow-automation/workflow-automation.css`
- `frontend/app/superadmin/workflow-automation/workflow-automation.api.js`
- `frontend/app/superadmin/workflow-automation/index.html`
- `frontend/app/superadmin/verifications/script.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/superadmin/controller/SuperAdminControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/superadmin/Module30PlatformGovernanceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/superadmin/Module31AuditAndComplianceIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/superadmin/Module35SuperAdminOperationsTest.java`
- `src/test/java/com/hyrrapp/modules/superadmin/service/SuperAdminServiceTest.java`
- `src/test/java/com/hyrrapp/modules/superadmin/SuperAdminJobPlatformOversightIntegrationTest.java`

### Filename-matched frontend test source files

- `frontend/tests/super-admin-job-operations.test.mjs`
- `frontend/tests/superadmin-referral-command-center.test.mjs`
- `frontend/tests/superadmin-referral-financial.test.mjs`
- `frontend/tests/superadmin-referral-fraud-investigation.test.mjs`
- `frontend/tests/superadmin-referral-killswitch.test.mjs`
- `frontend/tests/superadmin-referral-policy.test.mjs`

## Improved enterprise flow

**Target:** Step-up/MFA, least privilege and dual control; time-bound support access; tamper-evident audit; dry-run and reversible bulk actions; monitor all platform-wide data access.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Platform administration command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Platform administration rules and idempotency]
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

- Step-up/MFA, least privilege and dual control; time-bound support access; tamper-evident audit; dry-run and reversible bulk actions; monitor all platform-wide data access.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
