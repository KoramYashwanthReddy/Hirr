# Domain event bus audit

**Capability:** `event-bus`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/eventbus/`  
**Feature documentation:** [Overview](../../features/event-bus/overview.md) | [Flow](../../features/event-bus/flow.md) | [Backend](../../features/event-bus/backend.md) | [UI](../../features/event-bus/ui.md) | [Contracts/security/data](../../features/event-bus/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/eventbus/` contains **2 Java files**. Source presence is not runtime activation. Matching local core test files: **3**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Committed domain changes trigger downstream consumers.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as EventBusController
    participant Guard as Validation and access policy
    participant Logic as Domain service or policy
    participant Store as Domain-owned data boundary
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

### Local core test source files

- `src/test/java/com/hyrrapp/modules/eventbus/EventBusControllerTest.java`
- `src/test/java/com/hyrrapp/modules/eventbus/EventBusRoutingIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/eventbus/EventBusServiceTest.java`

### Filename-matched frontend test source files

- No filename-matched frontend test found; shared or browser tests may still exercise this capability.

## Improved enterprise flow

**Target:** Publish durable post-commit intent; version schemas; require idempotent consumers; observe lag/oldest age; provide authorized DLQ replay and reconciliation.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Domain event bus command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Domain event bus rules and idempotency]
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

- Publish durable post-commit intent; version schemas; require idempotent consumers; observe lag/oldest age; provide authorized DLQ replay and reconciliation.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
