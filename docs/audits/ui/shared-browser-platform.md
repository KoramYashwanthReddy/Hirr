# Shared browser platform audit

**Source scope:** `frontend/js/`, `frontend/app/common/`, browser API clients, workspace wrappers and shared assets.  
**Current flow:** Multiple shared clients/wrappers exist while workspace sources also contain many direct `fetch` calls; the current audit does not prove every route uses one consistent transport.

```mermaid
flowchart LR
    Workspace[Role workspace] --> Wrapper[Workspace wrapper]
    Wrapper --> Shared[Shared API clients / core utilities]
    Workspace -. some direct requests .-> Fetch[Direct fetch calls]
    Shared --> Proxy[Nginx proxy]
    Fetch --> Proxy
    Proxy --> API[Backend / gateway]
```

## Improved target flow

```mermaid
flowchart LR
    Workspace[Role workspace] --> Wrapper[Auth and workspace context]
    Wrapper --> Client[One approved shared request path]
    Client --> Safe[Correlation, timeout, cancel, upload/download,
    normalized error and safe retry policy]
    Safe --> Proxy[Explicit same-origin proxy]
    Proxy --> API[Server authorization and tenant checks]
    API --> Result[Persisted result / durable operation status]
    Result --> Client
    Client --> Workspace
```

## Audit and implementation checklist

- Inventory every shared client and direct fetch caller; migrate only by feature owner while preserving auth/error/upload behavior.
- Ensure tokens/secrets are not logged or exposed; do not automatically retry non-idempotent mutations.
- Propagate request/correlation IDs; normalize errors and distinguish validation, permission, conflict, timeout and retryable failures.
- Test cancellation, multipart uploads, downloads, session expiry, offline/reconnect and cross-origin/CORS behavior.
- Define shared accessibility patterns and safe DOM rendering; verify workspace test coverage by behavior rather than filename only.
