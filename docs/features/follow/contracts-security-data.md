# Follow contracts, security, and data

## Controller and route inventory

- **RelationshipIntegrityController.java** — `@RequestMapping("/api/v1/network/relationships")`; `@PostMapping("/block")`; `@DeleteMapping("/block/{targetId}")`; `@GetMapping("/blocked")`; `@GetMapping("/is-blocked")`; `@PostMapping("/report")`
- **FollowController.java** — `@RequestMapping`; `@PostMapping({"/api/v1/network/follows/{targetType}/{targetId}", "/api/v1/network/profiles/{targetType}/{targetId}/follow"})`; `@DeleteMapping({"/api/v1/network/follows/{targetType}/{targetId}", "/api/v1/network/profiles/{targetType}/{targetId}/follow"})`; `@GetMapping({"/api/v1/network/follows/status/{targetType}/{targetId}", "/api/v1/network/profiles/{targetType}/{targetId}/follow-status"})`; `@GetMapping({"/api/v1/network/profiles/{targetType}/{targetId}/followers", "/api/v1/network/follows/{targetType}/{targetId}/followers"})`; `@GetMapping({"/api/v1/network/profiles/{sourceType}/{sourceId}/following", "/api/v1/network/follows/{sourceType}/{sourceId}/following"})`; `@GetMapping({"/api/v1/network/profiles/{targetType}/{targetId}/counts", "/api/v1/network/follows/{targetType}/{targetId}/counts"})`; `@GetMapping({"/api/v1/network/counts/me", "/api/follows/counts/me"})`

## Security requirements

- Document the authenticated roles/authorities for each operation and enforce them on the server.
- Resolve user and tenant ownership from trusted server-side identity; do not trust submitted owner IDs.
- Validate inputs and constrain pagination, file size, URL targets, and bulk operation limits.
- Redact credentials, tokens, and sensitive personal data from logs and audit events.
- Make mutations idempotent when clients, providers, queues, or operators may retry them.

## Data requirements

Identify the owning entity and repository before changing persistence. Add indexes for measured access patterns, preserve tenant predicates, and ship schema changes through the approved migration flow. Define retention and export/deletion behavior for personal data.

## Contract verification

For each route, record method, path, request/response DTO, success/error status, role, tenant scope, and retry behavior. Test public, authorized, unauthorized, cross-tenant, duplicate, and dependency-failure cases. The source-level route list above is an inventory, not a complete API specification.

## Integration and system handoffs

Provider/event adapter candidates found in this package:

  - No direct outbound HTTP, event-publisher, or provider adapter match was found in this package; check neighboring domains for indirect calls.

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.


## Request, security, and data flow

This flow shows how a typical operation in the Follow feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

```mermaid
sequenceDiagram
    actor Caller
    participant API as Feature API
    participant Guard as Authentication and authorization
    participant Logic as Feature service
    participant Store as Feature data store
    Caller->>API: Submit validated feature request
    API->>Guard: Resolve identity, role, tenant, and scope
    Guard-->>API: Allow or reject
    API->>Logic: Execute feature rule
    Logic->>Store: Read or write within transaction
    Store-->>Logic: Persisted state or conflict
    Logic-->>API: Result DTO or domain error
    API-->>Caller: Status and safe response
```