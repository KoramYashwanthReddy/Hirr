# Interview contracts, security, and data

## Controller and route inventory

- **InterviewSchedulingController.java** — `@RequestMapping({"/api/recruitment/interviews/scheduling", "/api/v1/recruitment/interviews/scheduling"})`; `@PostMapping("/conflicts/check")`; `@PostMapping("/{interviewId}/schedule")`; `@PostMapping("/{interviewId}/reschedule")`; `@PostMapping("/{interviewId}/cancel")`; `@GetMapping("/{interviewId}/schedule")`; `@PostMapping("/{interviewId}/available-slots")`; `@GetMapping("/interviewers/{interviewerId}/availability")`
- **InterviewPlanningController.java** — `@RequestMapping({"/api/recruitment/interviews", "/api/v1/recruitment/interviews"})`; `@PostMapping("/plans")`; `@GetMapping("/plans/{id}")`; `@GetMapping("/plans")`; `@PostMapping("/plans/{id}/activate")`; `@PostMapping("/plans/{id}/archive")`; `@PostMapping("/plans/{id}/rounds")`; `@PutMapping("/plans/{id}/rounds/{roundId}")`
- **InterviewController.java** — `@GetMapping("/api/interviews")`; `@GetMapping("/api/interviews/summary")`; `@GetMapping("/api/interviews/schedulable-applications")`; `@PostMapping("/api/interviews/generate-meeting-link")`; `@PostMapping("/api/interviews")`; `@PostMapping("/api/applications/{applicationId}/interviews")`; `@GetMapping("/api/applications/{applicationId}/interviews")`; `@GetMapping("/api/interviews/{id}")`
- **CandidateInterviewScheduleController.java** — `@RequestMapping({"/api/candidate/interviews", "/api/v1/candidate/interviews"})`; `@GetMapping("/{interviewId}")`; `@GetMapping("/applications/{applicationId}")`
- **AdminInterviewController.java** — `@RequestMapping({"/api/admin/interviews", "/api/app/admin/interviews"})`; `@GetMapping`; `@GetMapping("/summary")`; `@GetMapping("/{id}")`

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

  - `InterviewSchedulingServiceImpl.java`

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.


## Request, security, and data flow

This flow shows how a typical operation in the Interview feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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