# Company contracts, security, and data

## Controller and route inventory

- **VerificationWorkflowConfigController.java** — `@RequestMapping("/api/admin/verification-workflows")`; `@GetMapping`; `@GetMapping("/{id}")`; `@GetMapping("/active")`; `@PostMapping`; `@PostMapping("/{id}/versions")`; `@PutMapping("/versions/{versionId}/stages")`; `@PostMapping("/versions/{versionId}/validate")`
- **VerificationSlaController.java** — `@RequestMapping({"/api/v1/company-verification/sla", "/api/admin/verifications/sla"})`; `@GetMapping("/policies")`; `@PostMapping("/policies")`; `@GetMapping("/dashboard")`; `@GetMapping("/cases/{caseId}")`; `@GetMapping("/cases/{caseId}/escalations")`; `@PostMapping("/cases/{caseId}/escalate")`; `@PostMapping("/cases/{caseId}/pause")`
- **VerificationSecurityController.java** — `@RequestMapping("/api/v1/verification/security")`; `@GetMapping("/retention/policy")`; `@PutMapping("/retention/policy")`; `@PostMapping("/retention/cleanup")`; `@GetMapping("/health")`
- **VerificationReportController.java** — `@RequestMapping({"/api/v1/company-verification/reports", "/api/company-verification/reports"})`; `@GetMapping("/analytics")`; `@GetMapping("/overview")`; `@GetMapping("/time-series")`; `@GetMapping("/status-distribution")`; `@GetMapping("/reviewer-workload")`; `@GetMapping("/sla")`; `@GetMapping("/documents")`
- **VerificationPermissionController.java** — `@RequestMapping({"/api/v1/company-verification/permissions", "/api/company-verification/permissions"})`; `@GetMapping("/effective")`; `@GetMapping("/matrix")`; `@GetMapping("/security-events")`
- **VerificationOperationalHealthController.java** — `@RequestMapping("/api/v1/verification/operations")`; `@GetMapping("/health")`; `@GetMapping("/metrics")`; `@GetMapping("/pool")`; `@GetMapping("/alerts")`
- **VerificationBulkActionController.java** — `@RequestMapping({"/api/v1/company-verification/bulk-actions", "/api/admin/verifications/bulk-actions"})`; `@PostMapping`; `@GetMapping("/{operationId}")`; `@GetMapping("/{operationId}/results")`; `@PostMapping("/{operationId}/retry")`; `@GetMapping("/reviewers")`; `@PostMapping("/export")`
- **VerificationBackgroundJobController.java** — `@RequestMapping({"/api/v1/company-verification/jobs", "/api/company-verification/jobs"})`; `@GetMapping("/metrics")`; `@GetMapping`; `@GetMapping("/{jobId}")`; `@GetMapping("/dead-letter")`; `@PostMapping("/{jobId}/retry")`; `@PostMapping("/{jobId}/cancel")`; `@PostMapping`
- **VerificationAuditController.java** — `@RequestMapping`; `@GetMapping({"/api/v1/company-verification/timeline", "/api/company-verification/timeline"})`; `@GetMapping("/api/v1/company-verification/cases/{caseId}/timeline")`; `@GetMapping("/api/v1/company-verification/cases/{caseId}/evidence-history")`; `@GetMapping({"/api/admin/verifications/{caseId}/audit-trail", "/api/super-admin/verifications/{caseId}/audit-trail"})`; `@GetMapping({"/api/admin/verifications/{caseId}/decisions", "/api/super-admin/verifications/{caseId}/decisions"})`; `@GetMapping({"/api/admin/verifications/{caseId}/field-history", "/api/super-admin/verifications/{caseId}/field-history"})`; `@GetMapping({"/api/admin/verifications/audit/search", "/api/super-admin/verifications/audit/search"})`
- **RoleActivationController.java** — `@RequestMapping("/api/role-activation")`; `@PostMapping`; `@GetMapping("/{id}")`; `@PatchMapping("/{id}")`; `@PostMapping("/{id}/confirm")`
- **PublicInvitationController.java** — `@RequestMapping("/api/invitations")`; `@GetMapping("/{token}/validate")`
- **DepartmentController.java** — `@RequestMapping("/api/company/departments")`; `@PostMapping`; `@GetMapping`; `@GetMapping("/summary")`; `@GetMapping("/{id}")`; `@PutMapping("/{id}")`; `@DeleteMapping("/{id}")`; `@GetMapping("/check-code")`
- **CompanyWorkProfileController.java** — `@GetMapping("/api/company/{companyId}/work-profile/me")`; `@PutMapping("/api/company/{companyId}/work-profile/me")`; `@GetMapping("/api/company/{companyId}/members/{memberId}/work-profile")`; `@PutMapping("/api/company/{companyId}/members/{memberId}/work-profile")`; `@GetMapping("/api/company/work-profiles/me")`; `@GetMapping("/api/recruiter/profile")`; `@PutMapping("/api/recruiter/profile")`; `@GetMapping("/api/interviewer/profile")`
- **CompanyViewController.java** — `@RequestMapping({"/api/companies/public", "/api/company/public"})`; `@GetMapping("/{companyId}")`; `@GetMapping("/name/{companyName}")`; `@GetMapping("/domain/{domain}")`; `@GetMapping("/{companyId}/jobs")`; `@GetMapping("/{companyId}/careers")`; `@GetMapping("/search")`; `@GetMapping("/similar")`
- **CompanyVerificationController.java** — `@RequestMapping({"/api/v1/company-verification", "/api/company-verification"})`; `@GetMapping("/workflow")`; `@GetMapping({"/workflow/stages/{stageKey}", "/stages/{stageKey}", "/stages/{stageKey}/draft"})`; `@PostMapping("/workflow/stages/{stageKey}/start")`; `@PutMapping({"/workflow/stages/{stageKey}/save", "/stages/{stageKey}/save", "/stages/{stageKey}/draft"})`; `@PostMapping("/workflow/stages/{stageKey}/submit")`; `@PostMapping("/workflow/stages/{stageKey}/review")`; `@PostMapping("/workflow/reopen")`
- **CompanyTenantController.java** — `@RequestMapping("/api")`; `@GetMapping("/company/{companyId}/tenant")`; `@PutMapping("/company/{companyId}/tenant/profile")`; `@PutMapping("/admin/companies/{companyId}/lifecycle")`; `@PostMapping("/company/{companyId}/ownership-transfer/direct")`; `@GetMapping("/company/{companyId}/ownership/can-remove/{memberId}")`
- **CompanyRegistrationFlowController.java** — `@RequestMapping("/api/company-registration")`; `@PostMapping("/submit")`; `@PostMapping("/draft")`; `@GetMapping("/draft")`; `@GetMapping("/check-domain")`
- **CompanyRegistrationController.java** — `@RequestMapping("/api/company/register")`; `@PostMapping({"/send-otp", "/email/send-otp"})`; `@PostMapping({"/verify-otp", "/email/verify-otp"})`; `@PostMapping({"/change-email", "/email/change-email"})`; `@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)`; `@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)`; `@PostMapping("/verify-email")`; `@GetMapping("/check-domain")`
- **CompanyManagementController.java** — `@RequestMapping("/api/company")`; `@GetMapping("/owner-profile")`; `@PutMapping("/owner-profile")`; `@GetMapping("/my-memberships")`; `@GetMapping("/active-context")`; `@PutMapping("/active-context")`; `@DeleteMapping("/active-context")`; `@GetMapping("/{companyId}/dashboard")`
- **CompanyJobController.java** — `@RequestMapping("/api/company/{companyId}/jobs")`; `@GetMapping`; `@GetMapping("/stats")`; `@GetMapping("/{jobId}")`; `@PostMapping`; `@PutMapping("/{jobId}")`; `@PatchMapping("/{jobId}/status")`; `@PostMapping("/{jobId}/publish")`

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

  - `CompanyVerificationStatusSynchronizationService.java`

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.


## Request, security, and data flow

This flow shows how a typical operation in the Company feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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