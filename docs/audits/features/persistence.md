# Database and data lifecycle audit

**Capability:** `persistence`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/persistence/`  
**Feature documentation:** [Overview](../../features/persistence/overview.md) | [Flow](../../features/persistence/flow.md) | [Backend](../../features/persistence/backend.md) | [UI](../../features/persistence/ui.md) | [Contracts/security/data](../../features/persistence/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/persistence/` contains **12 Java files**. Source presence is not runtime activation. Matching local core test files: **9**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Domain services read/write PostgreSQL and schema changes.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as Event consumer or scheduled worker
    participant Guard as Validation and access policy
    participant Logic as Domain service or policy
    participant Store as MigrationLedgerRepository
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

- See the linked feature UI guide; no direct UI file path was listed there.

### Local core test source files

- `src/test/java/com/hyrrapp/modules/persistence/DatabaseMigrationGovernanceTest.java`
- `src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipAndMigrationTest.java`
- `src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java`
- `src/test/java/com/hyrrapp/modules/persistence/Module16ScalarIdAndDomainReferenceArchitectureTest.java`
- `src/test/java/com/hyrrapp/modules/persistence/Module17PerServiceDatabaseArchitectureTest.java`
- `src/test/java/com/hyrrapp/modules/persistence/Module18TransactionalOutboxArchitectureTest.java`
- `src/test/java/com/hyrrapp/modules/persistence/Module19OutboxRelayArchitectureTest.java`
- `src/test/java/com/hyrrapp/modules/persistence/Module48ServiceDataIsolationAndMigrationRecoveryTest.java`
- `src/test/java/com/hyrrapp/modules/persistence/PersistenceIntegrityTest.java`

### Filename-matched frontend test source files

- No filename-matched frontend test found; shared or browser tests may still exercise this capability.

## Improved enterprise flow

**Target:** Select one migration authority; least-privilege database identities; tenant-scoped constraints/indexes; safe rolling compatibility; retention/partitioning; verified backup and restore.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Database and data lifecycle command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Database and data lifecycle rules and idempotency]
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

- Select one migration authority; least-privilege database identities; tenant-scoped constraints/indexes; safe rolling compatibility; retention/partitioning; verified backup and restore.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
