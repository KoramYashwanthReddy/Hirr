# Messaging flow

## Purpose and scope

This guide presents the feature flow in plain language and as a visual sequence. It follows the representative source path in [overview](overview.md) and [backend](backend.md). Alternate controllers may expose operations with different rules.

## Flow in plain language

1. A participant opens a permitted conversation and sends or reads a message.
2. The API checks membership, content rules, and attachment policy.
3. The service persists the message and dispatches configured realtime/notification effects.
4. Conversation views reconcile delivery/read state with persisted messages.

### Source handoffs

1. **Start:** `frontend/app/user/messaging/messaging.js` leads into `SuperAdminMessagingReliabilityController`.
2. **Rules:** `SuperAdminMessagingReliabilityController` delegates business decisions to `MessagingReliabilityServiceImpl`.
3. **Data:** the service reads or updates `DeadLetterMessageRepository`; transaction and ownership rules are enforced by the implementation.
4. **Return:** the endpoint maps the domain outcome to a response. Validation and authorization errors stop before protected changes.
5. **Optional work:** integrations and events run only where configured; asynchronous operations must expose durable status.

### UI entry points

- `frontend/app/user/messaging/messaging.js`
- `frontend/app/user/messaging/messaging.html`
- `frontend/app/user/messaging/messaging.api.js`
- `frontend/app/user/messaging/index.html`
- `frontend/app/superadmin/messaging/messaging.js`

### Backend entry points

- `SuperAdminMessagingReliabilityController.java`

### Provider and event hooks

No direct provider/event hook was identified in the feature overview inventory.

## Visual flow

This diagram follows the same action as the numbered walkthrough. Optional work is conditional on configuration; the error branch returns a safe failure response.

```mermaid
sequenceDiagram
    actor Caller as User or triggering process
    participant UI as Feature UI or API client
    participant Client as Feature request client
    participant Entry as SuperAdminMessagingReliabilityController
    participant Guard as Validation and access policy
    participant Logic as MessagingReliabilityServiceImpl
    participant Store as DeadLetterMessageRepository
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
```

## Failure and recovery

- Invalid input, missing identity, authorization failure, or tenant mismatch returns a safe error before protected state changes.
- Concurrent updates and duplicate submissions follow feature-specific version/idempotency rules; re-read state before retrying.
- Optional provider/event failures remain pending or failed when asynchronous and follow the owning integration retry/reconciliation policy.
- Use the request/correlation ID to trace UI, API, persistence, and provider work. Do not log credentials or sensitive payloads.

## Related documentation

- [Feature overview](overview.md)
- [Backend implementation and endpoint inventory](backend.md)
- [UI entry points](ui.md)
- [Contracts, security, and data](contracts-security-data.md)
- [Improvements and delivery plan](improvements.md)
