# Auth backend

## Implementation inventory

The core package contains **70 Java source files**. This inventory is generated from the current source tree and should be refreshed when ownership changes.

### Controllers

- `AuthController.java`
- `DeviceTrustController.java`
- `OAuthController.java`
- `TwoFactorController.java`

### Service and use-case types

- `AuthService.java`
- `CustomUserDetailsService.java`
- `DeviceTrustService.java`
- `OAuthService.java`
- `OAuthStateService.java`
- `OtpService.java`
- `RefreshTokenService.java`
- `TokenBlacklistService.java`
- `TwoFactorService.java`
- `UserSessionService.java`

### Persistence types

- `ExternalIdentity.java`
- `ExternalIdentityRepository.java`
- `RefreshTokenRepository.java`
- `UserRepository.java`

## Tests

12 test source files were found under the matching core test package.

Keep domain rules in services/use cases, request validation in DTOs, and authorization/tenant predicates at the service and data access boundary. Avoid cross-domain repository writes that bypass the owning domain.

## Source of truth

Review src/main/java/com/hyrrapp/modules/auth/ alongside src/test/java/, the active application configuration, and the applicable database migration. This inventory does not guarantee that every listed class is active at runtime.

## Request-to-data flow

```mermaid
sequenceDiagram
    actor Caller
    participant Entry as AuthController
    participant Guard as Validation and authorization
    participant UseCase as AuthServiceImpl
    participant Store as UserRepository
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

**Source path:** `src/main/java/com/hyrrapp/modules/auth/`. Primary classes: `AuthController`, `AuthServiceImpl`, `UserRepository`, and `User`.

### Handoffs

  - `GoogleOAuthClient.java`
  - `MicrosoftOAuthClient.java`

Confirm the concrete method, transaction boundary, repository predicate, and event/provider behavior before changing implementation. Read and write paths can have different controllers and authorization policies.

