# User contracts, security, and data

## Controller and route inventory

- **UserJobController.java** — `@RequestMapping("/api/jobs")`; `@GetMapping({"/{id}/eligibility", "/{id}/application-eligibility"})`; `@PostMapping({"/{id}/apply", "/{id}/applications"})`; `@GetMapping({"/{id}/applications", "/{id}/applicants"})`; `@GetMapping`; `@GetMapping("/top-companies")`; `@GetMapping("/{id}")`; `@GetMapping("/{id}/details")`
- **UserDataLifecycleController.java** — `@RequestMapping({"/api/profile", "/api/v1/profile"})`; `@GetMapping("/consents")`; `@PutMapping("/consents")`; `@GetMapping("/consents/history")`; `@GetMapping("/data-inventory")`; `@PostMapping("/data-export")`; `@GetMapping("/data-export/{exportId}")`; `@GetMapping("/data-export/download")`
- **UserController.java** — `@RequestMapping("/api/users")`; `@GetMapping("/me")`; `@PutMapping("/me")`; `@PutMapping("/me/password")`
- **ProfilePrivacyController.java** — `@RequestMapping({"/api/profile/privacy", "/api/v1/profile/privacy", "/api/users/me/profile/privacy"})`; `@GetMapping`; `@PutMapping`; `@GetMapping("/user/{userId}")`
- **ProfileController.java** — `@RequestMapping({"/api/profile", "/api/users/me/profile", "/api/v1/profile"})`; `@GetMapping("/completion")`; `@GetMapping`; `@GetMapping({"/view/{userId}", "/{userId}", "/user/{userId}"})`; `@PutMapping("/header-intro")`; `@PutMapping("/about")`; `@PutMapping("/contact-info")`; `@GetMapping("/preferences")`
- **ProfileAnalyticsController.java** — `@GetMapping({"/api/v1/profile/analytics/health", "/api/profile/analytics/health"})`; `@GetMapping({"/api/v1/profile/analytics/completeness", "/api/profile/analytics/completeness"})`; `@GetMapping({"/api/v1/profile/analytics/optimization", "/api/profile/analytics/optimization"})`; `@GetMapping({"/api/v1/profile/analytics/resume-consistency", "/api/profile/analytics/resume-consistency"})`; `@GetMapping({"/api/v1/profile/analytics/views", "/api/profile/analytics/views"})`; `@GetMapping({"/api/v1/profile/analytics/history", "/api/profile/analytics/history"})`; `@PostMapping({"/api/v1/profile/analytics/recommendations/{code}/status", "/api/profile/analytics/recommendations/{code}/status"})`; `@GetMapping({"/api/v1/recruiter/analytics/discovery", "/api/recruiter/analytics/discovery"})`
- **OnboardingController.java** — `@GetMapping("/api/users/me/onboarding")`; `@PutMapping("/api/users/me/onboarding/about")`; `@PutMapping("/api/users/me/onboarding/experience")`; `@PutMapping("/api/users/me/onboarding/skills")`; `@PutMapping("/api/users/me/onboarding/job-preferences")`; `@PutMapping("/api/users/me/onboarding/career-goals")`; `@PostMapping("/api/users/me/onboarding/complete")`; `@GetMapping("/api/users/me/profile-completion")`
- **JobPreferenceController.java** — `@RequestMapping("/api/users/me/job-preferences")`; `@GetMapping`; `@PutMapping`; `@DeleteMapping`
- **JobAlertController.java** — `@RequestMapping("/api/users/me/job-alerts")`; `@GetMapping`; `@GetMapping("/{id}")`; `@PostMapping`; `@PutMapping("/{id}")`; `@DeleteMapping("/{id}")`; `@PostMapping("/{id}/evaluate")`
- **AdminUserController.java** — `@RequestMapping({"/api/admin/users", "/api/app/admin/users"})`; `@GetMapping`; `@GetMapping("/{id}")`; `@GetMapping("/{id}/detail")`; `@PostMapping`; `@PutMapping("/{id}")`; `@PatchMapping("/{id}/role")`; `@PostMapping("/{id}/reset-password")`
- **AdminProfileGovernanceController.java** — `@RequestMapping({"/api/admin/governance", "/api/super-admin/governance"})`; `@GetMapping("/overview")`; `@GetMapping("/deletions")`; `@PostMapping("/deletions/{id}/review")`; `@GetMapping("/corrections")`; `@PostMapping("/corrections/{id}/review")`; `@GetMapping("/profile-completion")`
- **AdminDashboardController.java** — `@RequestMapping({"/api/admin/dashboard", "/api/app/admin/dashboard", "/api/admin/analytics", "/api/app/admin/analytics"})`; `@GetMapping({"/stats", "/overview"})`; `@GetMapping({"/user-growth", "/analytics/user-growth"})`; `@GetMapping({"/role-distribution", "/analytics/role-distribution"})`
- **AdminAuditLogController.java** — `@RequestMapping({"/api/admin/audit-logs", "/api/app/admin/audit-logs"})`; `@GetMapping`; `@GetMapping("/stats")`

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

This flow shows how a typical operation in the User feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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