# Notification preferences and delivery audit

**Capability:** `notification`  
**Static status:** source/UI/test inventory captured; production behavior **UNVERIFIED**.  
**Core source path:** `src/main/java/com/hyrrapp/modules/notification/`  
**Feature documentation:** [Overview](../../features/notification/overview.md) | [Flow](../../features/notification/flow.md) | [Backend](../../features/notification/backend.md) | [UI](../../features/notification/ui.md) | [Contracts/security/data](../../features/notification/contracts-security-data.md)

## Current state and evidence

`src/main/java/com/hyrrapp/modules/notification/` contains **22 Java files**. Source presence is not runtime activation. Matching local core test files: **7**. Counts are files, not test methods, passing checks, or runtime routes.

The current diagram is the feature guide's documented flow. Treat it as a hypothesis to check against the actual controller, service, repository, frontend caller, tests, and enabled deployment profile.

## Current documented flow

**Primary user action:** Business event becomes a user notification.

````mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as AdminNotificationDeliveryController
    participant Guard as Validation and access policy
    participant Logic as NotificationServiceImpl
    participant Store as NotificationPreferenceRepository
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

- `frontend/app/user/notifications/notifications.js`
- `frontend/app/hiring-manager/notifications/index.html`
- `frontend/app/user/notifications/notifications.html`
- `frontend/app/user/notifications/notifications.css`
- `frontend/app/user/notifications/notifications.api.js`
- `frontend/app/user/notifications/index.html`

### Local core test source files

- `src/test/java/com/hyrrapp/modules/notification/controller/NotificationControllerIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/notification/mapper/NotificationMapperTest.java`
- `src/test/java/com/hyrrapp/modules/notification/mapper/NotificationPreferenceMapperTest.java`
- `src/test/java/com/hyrrapp/modules/notification/Module27JobNotificationsAndAutomationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/notification/NotificationDeliveryWorkflowIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/notification/service/NetworkNotificationIntegrationTest.java`
- `src/test/java/com/hyrrapp/modules/notification/service/NotificationServiceTest.java`

### Filename-matched frontend test source files

- `frontend/tests/module27-job-notifications.test.mjs`
- `frontend/tests/network-notifications.test.mjs`
- `frontend/tests/referral-email-screening.test.mjs`

## Improved enterprise flow

**Target:** Durable inbox/delivery state; preference/consent/quiet-hour enforcement; idempotent retries; provider suppression/failover; authorized retry/replay and delivery metrics.

````mermaid
flowchart LR
    Actor[Authorized user / trusted event] --> UI[Accessible UI with explicit state]
    UI --> API[Validated Notification preferences and delivery command/query]
    API --> Auth[Identity, tenant, permission and consent]
    Auth --> Rules[Versioned Notification preferences and delivery rules and idempotency]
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

- Durable inbox/delivery state; preference/consent/quiet-hour enforcement; idempotent retries; provider suppression/failover; authorized retry/replay and delivery metrics.
- Test this as a complete journey, including valid, invalid, denied, empty, concurrent, retry, provider outage, and persisted-success outcomes where applicable.
- Record the owning team, data classification, tenant scope, retention/deletion, API/event compatibility, alert/runbook, migration/rollback, and accessible UI acceptance.

## Acceptance gate

Close only when source-to-UI behavior matches the contract; role, tenant, duplicate, concurrency, and failure cases have reproducible evidence; data/migration behavior is safe; and the capability is routed in the selected production profile. Use [platform readiness](../platform-readiness.md) for shared controls.
