# Jobs contracts, security, and data

## Controller and route inventory

- **SuperAdminJobController.java** — `@RequestMapping({"/api/v1/admin/background-jobs", "/api/super-admin/background-jobs"})`; `@GetMapping("/metrics")`; `@GetMapping`; `@GetMapping("/{jobId}")`; `@PostMapping("/{jobId}/retry")`; `@PostMapping("/{jobId}/cancel")`; `@PostMapping("/dispatch-now")`; `@PostMapping("/definitions/{jobType}/pause")`
- **JobStarController.java** — `@PutMapping("/api/jobs/{jobId}/star")`; `@DeleteMapping("/api/jobs/{jobId}/star")`; `@GetMapping("/api/jobs/{jobId}/star-status")`; `@PostMapping("/api/jobs/{jobId}/reconcile-stars")`; `@GetMapping("/api/users/me/starred-jobs")`

Star insertion is idempotent at the PostgreSQL unique key (`user_id`, `job_id`); only a newly inserted relationship increments `JobPosting.savedCount`, in the same transaction. This protects star counts when multiple backend instances receive the same user action concurrently.
- **JobPromotionController.java** — `@RequestMapping({"/api/v1/jobs/manage/{jobId}/promotions", "/api/jobs/manage/{jobId}/promotions"})`; `@GetMapping("/eligibility")`; `@PostMapping`; `@GetMapping`; `@GetMapping("/{promotionId}")`; `@PostMapping("/{promotionId}/cancel")`; `@PostMapping("/{promotionId}/impression")`; `@PostMapping("/{promotionId}/click")`
- **JobManagementController.java** — `@RequestMapping({"/api/v1/jobs/manage", "/api/jobs/manage"})`; `@PostMapping`; `@PostMapping("/draft")`; `@PutMapping("/draft/{id}")`; `@GetMapping("/drafts")`; `@GetMapping("/form-config")`; `@GetMapping("/{id}")`; `@GetMapping("/{id}/audit")`
- **JobFeedbackController.java** — `@RequestMapping("/api/jobs/{jobId}/feedback")`; `@PostMapping`; `@GetMapping("/my")`
- **JobCollectionController.java** — `@RequestMapping("/api/users/me/job-collections")`; `@PostMapping`; `@GetMapping`; `@GetMapping("/{collectionId}")`; `@GetMapping("/{collectionId}/jobs")`; `@PatchMapping("/{collectionId}")`; `@DeleteMapping("/{collectionId}")`; `@PutMapping("/{collectionId}/jobs/{jobId}")`
- **IndividualPosterController.java** — `@RequestMapping({"/api/v1/jobs/poster", "/api/jobs/poster"})`; `@GetMapping("/eligibility")`; `@PostMapping("/verify")`; `@GetMapping("/verification")`
- **AdminPosterVerificationController.java** — `@RequestMapping({"/api/v1/jobs/admin/poster-verifications", "/api/jobs/admin/poster-verifications"})`; `@GetMapping`; `@GetMapping("/{id}")`; `@PostMapping("/{id}/review")`; `@PostMapping("/{id}/approve")`; `@PostMapping("/{id}/reject")`; `@PostMapping("/users/{userId}/suspend")`; `@PostMapping("/users/{userId}/reinstate")`
- **AdminJobController.java** — `@RequestMapping({"/api/admin/jobs", "/api/app/admin/jobs"})`; `@GetMapping("/dashboard")`; `@GetMapping("/companies")`; `@GetMapping`; `@GetMapping("/{id}")`; `@PostMapping("/{id}/action")`; `@PostMapping("/{id}/publish")`; `@PostMapping("/{id}/pause")`
- **JobFraudReportController.java** — `@PostMapping({"/api/v1/jobs/{jobId}/reports", "/api/jobs/{jobId}/reports"})`; `@GetMapping({"/api/v1/my/job-reports", "/api/my/job-reports", "/api/v1/jobs/my/reports", "/api/jobs/my/reports"})`; `@GetMapping({"/api/v1/my/job-reports/paginated", "/api/my/job-reports/paginated"})`
- **EmployerVerificationController.java** — `@GetMapping({"/api/v1/employer/verification", "/api/employer/verification"})`; `@PostMapping({"/api/v1/employer/verification", "/api/employer/verification"})`
- **AdminModerationController.java** — `@GetMapping({"/api/v1/admin/job-reports", "/api/admin/job-reports"})`; `@GetMapping({"/api/v1/admin/job-reports/{reportId}", "/api/admin/job-reports/{reportId}"})`; `@PatchMapping({"/api/v1/admin/job-reports/{reportId}/status", "/api/admin/job-reports/{reportId}/status"})`; `@GetMapping({"/api/v1/admin/job-risk-assessments", "/api/admin/job-risk-assessments"})`; `@GetMapping({"/api/v1/admin/job-risk-assessments/job/{jobId}", "/api/admin/job-risk-assessments/job/{jobId}"})`; `@PostMapping({"/api/v1/admin/jobs/{jobId}/assess-risk", "/api/admin/jobs/{jobId}/assess-risk"})`; `@PostMapping({"/api/v1/admin/job-risk-assessments/{assessmentId}/override", "/api/admin/job-risk-assessments/{assessmentId}/override"})`; `@GetMapping({"/api/v1/admin/job-verification-requests", "/api/admin/job-verification-requests"})`
- **ReferenceDataController.java** — `@RequestMapping("/api/v1/reference-data")`; `@GetMapping("/bundle")`; `@GetMapping("/all")`; `@GetMapping("/categories")`; `@GetMapping("/categories/search")`; `@GetMapping("/categories/{id}")`; `@GetMapping("/skills/popular")`; `@GetMapping("/skills/search")`
- **AdminTaxonomyController.java** — `@RequestMapping("/api/super-admin/taxonomy")`; `@PostMapping("/categories")`; `@PutMapping("/categories/{id}")`; `@PatchMapping("/categories/{id}/status")`; `@PostMapping("/skills")`; `@PutMapping("/skills/{id}")`; `@PatchMapping("/skills/{id}/status")`; `@GetMapping("/skills")`
- **BulkJobController.java** — `@RequestMapping("/api/v1/jobs/bulk")`; `@GetMapping("/template")`; `@GetMapping("/template/fields")`; `@PostMapping(value = "/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`; `@PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`; `@GetMapping("/batches/{batchReference}")`; `@GetMapping("/batches/{batchReference}/errors-csv")`; `@GetMapping("/export")`
- **JobSyndicationController.java** — `@GetMapping(value = "/api/v1/jobs/syndication/feed.xml", produces = MediaType.APPLICATION_XML_VALUE)`; `@GetMapping(value = "/api/v1/jobs/syndication/jobs.json", produces = MediaType.APPLICATION_JSON_VALUE)`; `@GetMapping({"/api/v1/jobs/manage/{jobId}/integrations", "/api/jobs/manage/{jobId}/integrations"})`; `@PostMapping({"/api/v1/jobs/manage/{jobId}/integrations/{provider}", "/api/jobs/manage/{jobId}/integrations/{provider}"})`; `@PostMapping({"/api/v1/jobs/manage/{jobId}/integrations/{provider}/retry", "/api/jobs/manage/{jobId}/integrations/{provider}/retry"})`; `@DeleteMapping({"/api/v1/jobs/manage/{jobId}/integrations/{provider}", "/api/jobs/manage/{jobId}/integrations/{provider}"})`
- **DynamicJobFormController.java** — `@RequestMapping("/api/company/{companyId}/forms")`; `@PostMapping`; `@GetMapping("/{formId}")`; `@PutMapping("/{formId}")`; `@PostMapping("/{formId}/publish")`; `@GetMapping("/{formId}/versions")`; `@GetMapping("/{formId}/versions/{versionNumber}")`; `@GetMapping("/templates")`
- **CandidateJobFormController.java** — `@RequestMapping("/api/jobs/{jobId}/application-form")`; `@GetMapping`; `@PostMapping("/validate")`
- **JobPublicViewController.java** — `@GetMapping(value = {"/jobs/{slugOrId}", "/jobs/{slugOrId}/"}, produces = MediaType.TEXT_HTML_VALUE)`
- **JobSeoController.java** — `@GetMapping(value = {"/sitemap.xml", "/sitemap-jobs.xml"}, produces = MediaType.APPLICATION_XML_VALUE)`; `@GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)`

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

This flow shows how a typical operation in the Jobs feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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
