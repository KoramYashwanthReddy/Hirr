# Core application bootstrap audit

**Source:** `src/main/java/com/hyrrapp/HyrrAppApplication.java` plus root Maven/build/runtime entrypoints. **Static status:** present; startup behavior in each profile is unverified here.

## Current flow

```mermaid
flowchart LR
    Runtime[Container / Maven launcher] --> Main[HyrrAppApplication]
    Main --> Config[Spring profiles and component scan]
    Config --> Modules[Core domain modules]
    Modules --> Dependencies[PostgreSQL / Redis / providers]
```

## Improved target flow

```mermaid
flowchart LR
    Release[Immutable verified image] --> Config[Validated environment/profile]
    Config --> Secrets[Required secrets and integration checks]
    Secrets --> Startup[Migrations ready, startup probes bounded]
    Startup --> Readiness[Readiness only after safe dependencies]
    Readiness --> Traffic[Admitted production traffic]
    Traffic --> Drain[Graceful shutdown and in-flight completion]
```

## Audit tasks

- Verify profile-specific configuration precedence and fail-fast checks for enabled capabilities.
- Ensure schema migration is a separate explicit release step; bootstrapping only validates compatible schema.
- Bound startup/shutdown, prove liveness/readiness semantics, and avoid exposing detailed health to public callers.
- Confirm component scanning and scheduled work do not start duplicate cross-instance jobs without coordination.
- Record startup configuration (without secret values), build SHA, profile and dependency state for operations.
