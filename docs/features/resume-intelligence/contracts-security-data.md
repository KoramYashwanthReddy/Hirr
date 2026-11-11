# Resume intelligence contracts, security, and data

## Controller and route inventory

- **ResumeProcessingMonitoringController.java** — `@RequestMapping({"/api/v1/admin/resume-monitoring", "/api/admin/resume-monitoring"})`; `@GetMapping("/overview")`; `@GetMapping("/jobs")`; `@GetMapping("/jobs/{jobId}")`; `@GetMapping("/failures")`; `@PostMapping("/jobs/{jobId}/retry")`; `@GetMapping("/health")`; `@GetMapping("/activities")`
- **ResumeIntelligenceAdminController.java** — `@RequestMapping({"/api/v1/admin/resume-intelligence", "/api/admin/resume-intelligence"})`; `@GetMapping("/readiness")`; `@GetMapping("/components")`; `@GetMapping("/modules")`; `@GetMapping("/risks")`; `@GetMapping("/diagnostics")`; `@PostMapping("/verify")`
- **ResumeParsingQuotaController.java** — `@RequestMapping({"/api/v1/resume-parsing", "/api/resume-parsing"})`; `@GetMapping("/entitlement")`; `@GetMapping("/usage")`; `@GetMapping("/usage/history")`; `@GetMapping("/usage/{usageId}")`; `@PostMapping("/reserve")`
- **ResumeReviewController.java** — `@RequestMapping({"/api/v1/resume-review", "/api/resume-review"})`; `@PostMapping("/stages/create")`; `@GetMapping("/{stagingId}")`; `@GetMapping("/document/{documentId}")`; `@GetMapping("/version/{versionId}")`; `@GetMapping("/my-reviews")`; `@PostMapping("/{stagingId}/start")`; `@PutMapping("/{stagingId}/draft")`
- **ResumeDuplicateDetectionController.java** — `@PostMapping("/api/v1/candidates/me/resumes/duplicate-check")`; `@GetMapping("/api/v1/candidates/me/resumes/{documentId}/duplicate-check")`; `@GetMapping({"/api/v1/admin/duplicate-cases", "/api/admin/duplicate-cases"})`; `@GetMapping({"/api/v1/admin/duplicate-cases/{caseId}", "/api/admin/duplicate-cases/{caseId}"})`; `@PostMapping({"/api/v1/admin/duplicate-cases/{caseId}/review", "/api/admin/duplicate-cases/{caseId}/review"})`; `@PostMapping({"/api/v1/admin/duplicate-cases/{caseId}/reconcile", "/api/admin/duplicate-cases/{caseId}/reconcile"})`; `@GetMapping({"/api/v1/admin/duplicate-cases/{caseId}/audit", "/api/admin/duplicate-cases/{caseId}/audit"})`
- **ResumeVersionComparisonController.java** — `@RequestMapping({"/api/v1/candidates/me/resume-intelligence", "/api/candidates/me/resume-intelligence"})`; `@GetMapping("/resumes/{documentId}/versions")`; `@PostMapping("/resumes/{documentId}/compare")`; `@GetMapping("/resumes/{documentId}/compare")`
- **CandidateResumeIntelligenceController.java** — `@RequestMapping({"/api/v1/candidates/me/resume-intelligence", "/api/candidates/me/resume-intelligence"})`; `@GetMapping("/dashboard")`; `@GetMapping("/resumes/{documentId}")`; `@PostMapping("/resumes/{documentId}/retry")`; `@PostMapping("/resumes/{documentId}/stages/create")`; `@PutMapping("/staging/{stagingId}/draft")`; `@PostMapping("/staging/{stagingId}/submit")`; `@PostMapping("/staging/{stagingId}/approve")`
- **CandidateProfileEnrichmentController.java** — `@RequestMapping({"/api/v1/candidate-profile/enrichment", "/api/candidate-profile/enrichment"})`; `@PostMapping("/trigger")`; `@GetMapping("/latest")`; `@GetMapping("/{enrichmentId}")`; `@GetMapping("/history")`; `@GetMapping("/{enrichmentId}/changes")`; `@GetMapping("/conflicts")`; `@GetMapping("/conflicts/{conflictId}")`
- **ResumeJobAlignmentController.java** — `@GetMapping("/api/v1/candidates/me/resume-intelligence/jobs/eligible")`; `@PostMapping("/api/v1/candidates/me/resume-intelligence/jobs/{jobId}/alignment")`; `@GetMapping("/api/v1/candidates/me/resume-intelligence/jobs/{jobId}/alignment")`; `@GetMapping("/api/v1/recruiter/jobs/{jobId}/candidates/{candidateId}/alignment")`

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

  - `ResumeIntelligenceReadinessServiceImpl.java`
  - `ResumeProcessingOrchestratorImpl.java`

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.


## Request, security, and data flow

This flow shows how a typical operation in the Resume Intelligence feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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