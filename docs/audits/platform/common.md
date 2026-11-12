# Core shared components audit

**Source scope:** `src/main/java/com/hyrrapp/common/` (**207 Java files**); local tests under `src/test/java/com/hyrrapp/common/` (**46 Java files**). Counts are file inventory, not quality or passing test evidence.

## Current flow

```mermaid
flowchart LR
    Feature[Core feature module] --> Shared[Common DTO / policy / utilities]
    Shared --> Feature
    Feature --> Infra[Persistence, cache, events, providers]
```

## Improved target flow

```mermaid
flowchart LR
    Feature[Owning domain] --> Contract[Stable documented shared contract]
    Contract --> Shared[Small versioned common capability]
    Shared --> Test[Compatibility and security tests]
    Test --> Consumer[Explicit consumers]
    Consumer --> Telemetry[Ownership, metrics and deprecation path]
```

## Audit tasks

- Inventory shared types by owner and consumer; remove duplicate/obsolete abstractions only with migration evidence.
- Keep domain policy and writes in owning modules; avoid shared global helpers bypassing tenant authorization or validation.
- Define API/event DTO compatibility and deprecation policy; test serialized contract compatibility.
- Review utility behavior for PII/secrets in logs, unsafe serialization, time/currency conversions and hidden network calls.
- Keep the source/test footprint maintainable: package boundaries, ownership, focused tests and no dependency cycles.
