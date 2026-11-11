# Messaging backend

## Implementation inventory

The core package contains **34 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `SuperAdminMessagingReliabilityController.java`

### Service and use-case types

- `ConsumerBackpressureService.java`
- `DeadLetterQueueService.java`
- `EventReconciliationService.java`
- `MessageReplayService.java`
- `MessagingReliabilityService.java`

### Persistence types

- `DeadLetterMessageEntity.java`
- `DeadLetterMessageRepository.java`
- `EventReconciliationItemEntity.java`
- `EventReconciliationItemRepository.java`
- `EventReconciliationRunEntity.java`
- `EventReconciliationRunRepository.java`

## Tests

1 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/messaging/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as SuperAdminMessagingReliabilityController
    participant Guard as Validation and authorization
    participant UseCase as MessagingReliabilityServiceImpl
    participant Store as DeadLetterMessageRepository
    participant DB as Database/read model
    participant Hook as Optional integration boundary

    Caller->>Entry: Send feature command or query
    Entry->>Guard: Validate input, identity, role, tenant, and state
    Guard-->>Entry: Allow or reject
    Entry->>UseCase: Invoke domain operation
    UseCase->>Store: Load state and enforce ownership/version rules
    Store->>DB: Read or persist the operation
    DB-->>Store: Persisted result
    Store-->>UseCase: Domain state
    opt Hook is configured for this workflow
      UseCase->>Hook: Publish/call with correlation and idempotency context
      Hook-->>UseCase: Accepted, rejected, or retryable result
    end
    UseCase-->>Entry: Result or domain error
    Entry-->>Caller: Stable response DTO/status
```

**Source path:** `src/main/java/com/hyrrapp/modules/messaging/`. Primary classes: `SuperAdminMessagingReliabilityController`, `MessagingReliabilityServiceImpl`, `DeadLetterMessageRepository`, and `DeadLetterMessage`.

### Handoffs

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

