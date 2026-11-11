# Application contracts, security, and data

## Controller and route inventory

- **RecruitmentPipelineController.java** — `@RequestMapping({"/api/recruiter/pipeline", "/api/v1/recruiter/pipeline"})`; `@GetMapping("/board")`; `@GetMapping("/stages")`; `@PostMapping("/stages")`; `@PostMapping("/move")`; `@PostMapping("/applications/{id}/assign")`; `@PostMapping("/applications/{id}/unassign")`; `@PostMapping("/applications/{id}/evaluations")`
- **RecruiterJobApplicationController.java** — `@RequestMapping({"/api/recruiter/applications", "/api/v1/recruiter/applications"})`; `@GetMapping`; `@GetMapping("/metrics")`; `@GetMapping("/{id}")`; `@RequestMapping(value = "/{id}/status", method = {RequestMethod.PATCH, RequestMethod.PUT})`; `@PatchMapping("/{id}/stage")`; `@GetMapping("/{id}/history")`; `@PostMapping("/{id}/assign")`
- **JobApplicationController.java** — `@RequestMapping({"/api/applications", "/api/v1/applications"})`; `@GetMapping({"/jobs/{jobId}/eligibility", "/v1/jobs/{jobId}/eligibility"})`; `@PostMapping`; `@PostMapping({"/jobs/{jobId}/apply", "/v1/jobs/{jobId}/apply", "/jobs/{jobId}/applications", "/v1/jobs/{jobId}/applications"})`; `@PostMapping("/{id}/withdraw")`; `@GetMapping({"", "/me"})`; `@GetMapping("/{id}")`; `@PostMapping("/{id}/notes")`
- **ApplicationPipelineController.java** — `@RequestMapping("/api/applications")`; `@PatchMapping("/{id}/status")`; `@PatchMapping({"/{id}/stage", "/{id}/phase"})`; `@PostMapping({"/{id}/assign", "/{id}/recruiter"})`; `@PostMapping("/{id}/reopen")`; `@GetMapping({"/{id}/status-history", "/{id}/stage-history", "/{id}/history"})`; `@GetMapping("/pipeline")`; `@GetMapping("/pipeline/summary")`
- **AdminJobApplicationController.java** — `@RequestMapping({"/api/admin/applications", "/api/app/admin/applications"})`; `@GetMapping`; `@GetMapping("/pipeline")`; `@GetMapping("/summary")`; `@GetMapping("/analytics")`; `@GetMapping("/{id}/full-details")`; `@GetMapping("/contact-templates")`
- **ApplicationTransparencyController.java** — `@RequestMapping({"/api/applications", "/api/v1/applications"})`; `@GetMapping("/{applicationId}/transparency")`; `@GetMapping("/{applicationId}/commitments")`
- **RecruiterResponseCommitmentController.java** — `@RequestMapping({"/api/recruiter", "/api/v1/recruiter"})`; `@PostMapping("/applications/{applicationId}/commitments")`; `@GetMapping("/applications/{applicationId}/commitments")`; `@PutMapping("/commitments/{commitmentId}/revise")`; `@PostMapping("/commitments/{commitmentId}/fulfill")`; `@PostMapping("/commitments/{commitmentId}/cancel")`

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

### Pipeline board page contract

The board route accepts optional `page` and `size` query parameters. `page` is zero-based; `size` defaults to `50` and is capped at `100`. The response adds `page`, `pageSize`, `totalPages`, and `hasNext`. `candidates` and each column's `applications` contain the requested page, while `totalApplications`, column `count`, and `summary` describe the full filtered result set. Clients should use `hasNext` to request another page and append its cards.


## Request, security, and data flow

This flow shows how a typical operation in the Application feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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
