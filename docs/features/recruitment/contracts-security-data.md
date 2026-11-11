# Recruitment contracts, security, and data

## Controller and route inventory

- **ScreeningWorkflowController.java** — `@RequestMapping({"/api/recruitment/screening", "/api/v1/recruitment/screening", "/api/recruiter/screening"})`; `@PostMapping("/jobs/{jobId}/criteria")`; `@GetMapping("/jobs/{jobId}/criteria")`; `@GetMapping("/jobs/{jobId}/criteria/versions")`; `@PostMapping({"/submit", "/assessments"})`; `@GetMapping("/applications/{applicationId}")`; `@PostMapping({"/applications/{applicationId}/evaluate", "/evaluate/{applicationId}"})`; `@GetMapping({"", "/queue"})`
- **RecruitmentWorkflowController.java** — `@RequestMapping({"/api/recruitment/workflow", "/api/v1/recruitment/workflow"})`; `@GetMapping("/rules")`; `@PostMapping("/applications/{applicationId}/action")`
- **RecruitmentTaskController.java** — `@RequestMapping({"/api/recruitment/tasks", "/api/v1/recruitment/tasks"})`; `@PostMapping("/assign")`; `@PatchMapping("/{id}/status")`; `@PutMapping("/{id}/reassign")`; `@PostMapping("/{id}/cancel")`; `@PostMapping("/overdue/scan")`; `@GetMapping("/my")`; `@GetMapping("/company")`
- **RecruitmentDocumentController.java** — `@RequestMapping({"/api/recruitment/documents", "/api/v1/recruitment/documents"})`; `@PostMapping(value = "/applications/{applicationId}/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`; `@GetMapping("/applications/{applicationId}")`; `@GetMapping("/{id}")`; `@GetMapping("/{id}/download")`; `@GetMapping("/{id}/preview")`; `@PostMapping("/{id}/verify")`; `@PostMapping("/{id}/reject")`
- **RecruitmentConsumerOperationsController.java** — `@RequestMapping({"/api/v1/recruiter/consumer-inbox", "/api/v1/admin/recruitment/consumer-inbox"})`; `@GetMapping({"/health", "/metrics"})`; `@GetMapping("/quarantined")`; `@PostMapping("/replay/{id}")`; `@PostMapping("/recover-stale")`; `@PostMapping("/purge")`
- **RecruiterPreHireVerificationController.java** — `@RequestMapping({"/api/recruitment/pre-hire", "/api/v1/recruitment/pre-hire"})`; `@PostMapping("/workflows")`; `@GetMapping("/workflows/{id}")`; `@GetMapping("/workflows/application/{applicationId}")`; `@PostMapping("/cases/{caseId}/review")`; `@PostMapping("/cases/{caseId}/waive")`; `@GetMapping("/workflows/{id}/readiness")`; `@PostMapping("/workflows/{id}/confirm-hiring")`
- **RecruiterOfferDeliveryController.java** — `@RequestMapping({"/api/recruitment/offers", "/api/v1/recruitment/offers"})`; `@PostMapping("/{id}/deliver")`; `@PostMapping("/{id}/resend")`; `@GetMapping("/{id}/delivery-history")`; `@GetMapping("/{id}/negotiations")`; `@PostMapping("/negotiations/{proposalId}/respond")`; `@PostMapping("/{id}/extend-deadline")`; `@PostMapping("/{id}/withdraw")`
- **RecruiterCommunicationController.java** — `@RequestMapping({"/api/recruitment/communications", "/api/v1/recruitment/communications", "/api/recruiter/communications"})`; `@PostMapping("/send")`; `@GetMapping("/application/{applicationId}")`; `@GetMapping("/candidate/{candidateId}")`; `@GetMapping("/{id}")`; `@PostMapping("/{id}/resend")`; `@GetMapping("/{id}/delivery-attempts")`; `@GetMapping("/templates")`
- **JobOfferController.java** — `@RequestMapping({"/api/recruitment/offers", "/api/v1/recruitment/offers"})`; `@PostMapping("/validate")`; `@PostMapping("/draft")`; `@PostMapping`; `@PostMapping("/{id}/approve")`; `@PostMapping("/{id}/reject")`; `@PostMapping("/{id}/return")`; `@PostMapping("/{id}/supersede")`
- **HiringCollaborationController.java** — `@RequestMapping({"/api/recruitment/decisions", "/api/v1/recruitment/decisions"})`; `@GetMapping("/eligibility")`; `@PostMapping("/draft")`; `@PostMapping`; `@PostMapping("/{id}/approve")`; `@PostMapping("/{id}/reject")`; `@PostMapping("/{id}/return")`; `@PostMapping("/{id}/supersede")`
- **CandidatePreHireController.java** — `@RequestMapping({"/api/candidate/pre-hire", "/api/v1/candidate/pre-hire"})`; `@GetMapping("/my-workflow")`; `@PostMapping("/cases/{caseId}/submit-evidence")`; `@GetMapping("/cases/{caseId}/evidence")`
- **CandidateOfferController.java** — `@RequestMapping({"/api/candidate/offers", "/api/v1/candidate/offers"})`; `@GetMapping`; `@GetMapping("/{id}")`; `@PostMapping("/{id}/viewed")`; `@GetMapping("/{id}/document")`; `@PostMapping("/{id}/counterproposal")`; `@PostMapping("/{id}/accept")`; `@PostMapping("/{id}/decline")`
- **CandidateCommunicationController.java** — `@RequestMapping({"/api/candidate/communications", "/api/v1/candidate/communications"})`; `@GetMapping("/my")`; `@PostMapping("/{communicationId}/read")`; `@PostMapping("/{communicationId}/reply")`
- **RecruiterTalentPoolController.java** — `@RequestMapping("/api/v1/recruiter")`; `@PostMapping("/talent-pools")`; `@GetMapping("/talent-pools")`; `@GetMapping("/talent-pools/{poolId}")`; `@PutMapping("/talent-pools/{poolId}")`; `@DeleteMapping("/talent-pools/{poolId}")`; `@PostMapping("/talent-pools/{poolId}/members")`; `@DeleteMapping("/talent-pools/{poolId}/members/{candidateUserId}")`
- **RecruitmentConsistencyOperationsController.java** — `@RequestMapping({"/api/v1/recruiter/consistency", "/api/v1/admin/recruitment/consistency"})`; `@GetMapping({"/health", "/status"})`; `@GetMapping("/discrepancies")`; `@PostMapping("/reconcile/sweep")`; `@PostMapping("/reconcile/offer/{offerId}")`; `@PostMapping("/reconcile/hiring/{confirmationId}")`; `@PostMapping("/reconcile/interview/{interviewId}")`; `@PostMapping("/compensate/interview/{interviewId}")`
- **RecruitmentJobOperationsController.java** — `@RequestMapping("/api/v1/recruitment/jobs")`; `@GetMapping`; `@GetMapping("/dead-letter")`; `@PostMapping("/{jobId}/retry")`; `@PostMapping("/{jobId}/cancel")`; `@GetMapping("/metrics")`; `@GetMapping("/deliveries")`; `@PostMapping("/deliveries/{deliveryRef}/retry")`
- **RecruitmentAnalyticsController.java** — `@GetMapping("/api/v1/recruitment/analytics/funnel")`; `@GetMapping("/api/v1/recruitment/analytics/offers")`; `@GetMapping("/api/v1/recruitment/analytics/interviews")`; `@GetMapping("/api/v1/recruitment/analytics/durations")`; `@GetMapping("/api/v1/recruitment/analytics/operations")`; `@GetMapping("/api/v1/recruitment/analytics/export")`; `@PostMapping("/api/v1/recruitment/analytics/reconcile")`; `@GetMapping("/api/recruiter/analytics")`
- **HiringCalibrationController.java** — `@RequestMapping("/api/v1/recruiter/calibration")`; `@GetMapping("/workspaces")`; `@GetMapping("/workspaces/{workspaceId}")`; `@GetMapping("/workspaces/{workspaceId}/reviewers")`; `@GetMapping("/workspaces/{workspaceId}/scorecard-matrix")`; `@GetMapping("/workspaces/{workspaceId}/topics")`; `@PostMapping("/workspaces/{workspaceId}/topics")`; `@PostMapping("/topics/{topicId}/resolve")`
- **SalaryComparisonController.java** — `@RequestMapping({"/api/v1/salary-transparency", "/api/candidate/salary-transparency", "/api/v1/candidate/salary-transparency"})`; `@GetMapping("/job/{jobId}")`; `@GetMapping("/offer/{offerId}")`; `@PostMapping("/compare")`; `@GetMapping("/saved-comparisons")`; `@GetMapping("/saved-comparisons/{id}")`; `@PostMapping("/saved-comparisons")`; `@PutMapping("/saved-comparisons/{id}")`
- **FairHiringController.java** — `@RequestMapping("/api/v1/recruiter/fair-hiring")`; `@GetMapping("/jobs/{jobId}/config")`; `@PutMapping("/jobs/{jobId}/config")`; `@PostMapping("/applications/{applicationId}/reveal")`; `@GetMapping("/applications/{applicationId}/reveal-history")`; `@GetMapping("/applications/{applicationId}/status")`; `@GetMapping("/jobs/{jobId}/audit-logs")`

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

This flow shows how a typical operation in the Recruitment feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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