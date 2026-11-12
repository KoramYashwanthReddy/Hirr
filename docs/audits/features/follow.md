# Social follow and network audit

**Capability:** `follow`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/follow/`  
**Feature documentation:** [Overview](../../features/follow/overview.md) | [Flow](../../features/follow/flow.md) | [Backend](../../features/follow/backend.md) | [UI](../../features/follow/ui.md) | [Contracts/security/data](../../features/follow/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/follow/` contains **27 Java files**. Source presence is not runtime activation. Matching local core test files: **10**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** User follows or discovers another profile.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as FollowController
    participant Guard as Validation and access policy
    participant Logic as FollowServiceImpl
    participant Store as BlockRepository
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

- `frontend/app/user/settings/forms/people-unfollowed/people-unfollowed.js`
- `frontend/app/user/settings/forms/people-unfollowed/people-unfollowed.html`
- `frontend/app/user/settings/forms/people-unfollowed/people-unfollowed.css`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/follow/controller/FollowControllerTest.java`
- `src/test/java/com/hyrrapp/modules/follow/domain/ProfileIdentityTest.java`
- `src/test/java/com/hyrrapp/modules/follow/domain/RoleIntegrationMatrixTest.java`
- `src/test/java/com/hyrrapp/modules/follow/repository/FollowRepositoryTest.java`
- `src/test/java/com/hyrrapp/modules/follow/security/FollowSecurityHardeningTest.java`
- `src/test/java/com/hyrrapp/modules/follow/service/FollowConcurrencyTest.java`
- `src/test/java/com/hyrrapp/modules/follow/service/FollowServiceTest.java`
- `src/test/java/com/hyrrapp/modules/follow/service/NetworkDiscoveryServiceTest.java`
- `src/test/java/com/hyrrapp/modules/follow/service/ProfileIdentityServiceTest.java`
- `src/test/java/com/hyrrapp/modules/follow/service/RelationshipIntegrityServiceTest.java`

### Filename-matched frontend test source files

- `frontend/tests/follow-components.test.mjs`
- `frontend/tests/platform-wide-following.test.mjs`

## Improved enterprise flow

**Target:** Honor visibility/consent and blocks across search/recommendations; prevent enumeration; add report/abuse limits; clean dependent relationships on deletion.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Social follow and network command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Social follow and network rules and idempotency]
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

- Honor visibility/consent and blocks across search/recommendations; prevent enumeration; add report/abuse limits; clean dependent relationships on deletion.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
