# Anomaly detection audit

**Capability:** `anomaly`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/anomaly/`  
**Feature documentation:** [Overview](../../features/anomaly/overview.md) | [Flow](../../features/anomaly/flow.md) | [Backend](../../features/anomaly/backend.md) | [UI](../../features/anomaly/ui.md) | [Contracts/security/data](../../features/anomaly/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/anomaly/` contains **24 Java files**. Source presence is not runtime activation. Matching local core test files: **4**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Signals are evaluated and findings are surfaced.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as ReferralAnomalyController
    participant Guard as Validation and access policy
    participant Logic as ReferralAnomalyDetectionServiceImpl
    participant Store as ReferralAnomalyFindingRepository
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

- `frontend/app/admin/referral/risk.js`
- `frontend/app/admin/referral/risk.html`
- `frontend/app/admin/referral/risk.css`
- `frontend/app/admin/referral/risk.api.js`
- `frontend/app/admin/referral/anomaly.js`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/anomaly/controller/ReferralAnomalyControllerTest.java`
- `src/test/java/com/hyrrapp/modules/anomaly/service/ReferralAnomalyDetectionServiceTest.java`
- `src/test/java/com/hyrrapp/modules/anomaly/util/DeviceSignalNormalizerTest.java`
- `src/test/java/com/hyrrapp/modules/anomaly/util/TrustedNetworkResolverTest.java`

### Filename-matched frontend test source files

- `frontend/tests/referral-anomaly.test.mjs`

## Improved enterprise flow

**Target:** Record signal provenance, confidence and policy version; distinguish alert from confirmed incident; provide reviewer assignment, false-positive correction, escalation and outcome feedback.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Anomaly detection command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Anomaly detection rules and idempotency]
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

- Record signal provenance, confidence and policy version; distinguish alert from confirmed incident; provide reviewer assignment, false-positive correction, escalation and outcome feedback.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
