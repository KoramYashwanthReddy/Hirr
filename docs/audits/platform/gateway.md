# Core gateway package audit

**Source scope:** `src/main/java/com/hyrrapp/gateway/` (**9 Java files**); local tests under `src/test/java/com/hyrrapp/gateway/` (**2 Java files**). This package is distinct from `services/hyrrapp-gateway` and their production ownership must be reconciled.

## Current flow

```mermaid
flowchart LR
    Client[Browser / API client] --> Edge[Frontend proxy / ingress]
    Edge --> CoreGateway[Core gateway package]
    CoreGateway --> Configured[Configured services or core routes]
```

## Improved target flow

```mermaid
flowchart LR
    Client[Untrusted client] --> Ingress[TLS ingress / rate limit]
    Ingress --> Gateway[One authoritative gateway]
    Gateway --> Auth[Authenticate and strip spoofable internal headers]
    Auth --> Route[Explicit route owner and timeout]
    Route --> Service[Authorized destination]
    Service --> Trace[Correlation, metrics and audit]
    Trace --> Client
```

## Audit tasks

- Map core gateway and service gateway routes to the chosen production topology; remove ambiguous/duplicate ingress ownership.
- Strip client-provided internal identity/service headers and inject verified request context only at trusted boundaries.
- Add bounded connect/read timeouts, body/header limits, rate policies, safe error mapping and route-level metrics.
- Test auth propagation, path normalization, host/forwarded headers, CORS, websocket upgrades and direct service bypass.
- Keep gateway endpoint discovery/config diagnostics free of internal URLs/secrets when exposed publicly.
