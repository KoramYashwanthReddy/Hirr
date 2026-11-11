# Candidate contracts, security, and data

## Controller and route inventory

- **CandidateResumeController.java** — `@RequestMapping("/api/v1/candidates")`; `@PostMapping("/me/resumes/{id}/extract")`; `@GetMapping("/me/resumes/{id}/extraction")`; `@GetMapping(value = "/me/resumes/{id}/normalized-text", produces = MediaType.TEXT_PLAIN_VALUE)`; `@GetMapping("/me/resumes/{id}/layout")`; `@GetMapping("/me/resumes/{id}/versions/{versionNumber}/layout")`; `@PostMapping("/me/resumes/{id}/adapt-layout")`; `@GetMapping("/me/resumes/{id}/sections")`
- **CandidateProfileController.java** — `@RequestMapping("/api/v1/candidates")`; `@GetMapping("/me/profile")`; `@PostMapping("/me/profile/initialize")`; `@PutMapping("/me/profile")`; `@GetMapping("/{candidateId}/profile")`; `@GetMapping("/me/completeness")`; `@PutMapping("/me/visibility")`; `@GetMapping("/me/privacy")`
- **CandidateApplicationDocumentController.java** — `@RequestMapping({"/api/v1/candidates/applications/{applicationId}/documents", "/api/candidates/applications/{applicationId}/documents"})`; `@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`; `@PostMapping("/attach")`; `@GetMapping`; `@GetMapping("/{id}/download")`
- **CandidateInterviewPrepController.java** — `@RequestMapping("/api/v1/candidates/interview-prep")`; `@GetMapping("/dashboard")`; `@GetMapping("/entitlements")`; `@GetMapping("/plans")`; `@PostMapping("/plans")`; `@GetMapping("/plans/{id}")`; `@PutMapping("/plans/{id}")`; `@PatchMapping("/plans/{id}/complete")`
- **CandidatePlannerController.java** — `@RequestMapping("/api/v1/candidates/planner")`; `@GetMapping("/dashboard")`; `@GetMapping("/applications")`; `@PutMapping("/applications/{applicationId}/priority")`; `@DeleteMapping("/applications/{applicationId}/priority")`; `@GetMapping("/tasks")`; `@GetMapping("/tasks/{taskId}")`; `@PostMapping("/tasks")`
- **CandidateCareerAnalyticsController.java** — `@RequestMapping("/api/v1/candidates/analytics")`; `@GetMapping("/overview")`; `@GetMapping("/funnel")`; `@GetMapping("/interviews")`; `@GetMapping("/response-times")`; `@GetMapping("/time-series")`; `@GetMapping("/comparison")`; `@GetMapping("/drill-down")`
- **CareerPassportController.java** — `@GetMapping("/api/v1/candidates/passport/me")`; `@GetMapping("/api/v1/candidates/passport/export")`; `@GetMapping("/api/v1/candidates/passport/cover-letters")`; `@GetMapping("/api/v1/candidates/passport/cover-letters/{id}")`; `@PostMapping("/api/v1/candidates/passport/cover-letters")`; `@PutMapping("/api/v1/candidates/passport/cover-letters/{id}")`; `@DeleteMapping("/api/v1/candidates/passport/cover-letters/{id}")`; `@PutMapping("/api/v1/candidates/passport/cover-letters/{id}/default")`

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

This flow shows how a typical operation in the Candidate feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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