# Identity backend

## Implementation inventory

The core package contains **8 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `IdentityController.java`

### Service and use-case types

- `IdentityService.java`

### Persistence types

- `IdentityLoginStateRepository.java`
- `IdentityProviderConfigurationRepository.java`

## Tests

No test source was found under a matching core test package. Cross-domain tests may still cover this capability; verify coverage before release.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/identity/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as IdentityController
    participant Guard as Validation and authorization
    participant UseCase as IdentityServiceImpl
    participant Store as IdentityLoginStateRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/identity/`. Primary classes: `IdentityController`, `IdentityServiceImpl`, `IdentityLoginStateRepository`, and `IdentityLoginState`.

### Handoffs

  - `IdentityServiceImpl.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

