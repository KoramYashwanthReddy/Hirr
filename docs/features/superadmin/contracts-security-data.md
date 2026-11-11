# Superadmin contracts, security, and data

## Controller and route inventory

- **SystemHealthAdminController.java** — `@RequestMapping({"/api/admin/system-health", "/api/app/admin/system-health", "/api/super-admin/system-health"})`; `@GetMapping("/overview")`; `@GetMapping("/services/{serviceName}/logs")`; `@PostMapping("/services/{serviceName}/actions")`; `@PostMapping("/diagnostic-check")`; `@GetMapping("/alerts")`; `@PutMapping("/alerts")`; `@GetMapping("/incidents")`
- **SuperAdminSubscriptionOperationsController.java** — `@RequestMapping("/api/super-admin/billing/operations")`; `@GetMapping("/overview")`; `@GetMapping("/subscriptions")`; `@GetMapping("/subscriptions/{id}")`; `@GetMapping("/payments")`; `@GetMapping("/recovery-cases")`; `@GetMapping("/refunds")`; `@GetMapping("/invoices")`
- **SuperAdminSagaController.java** — `@RequestMapping({"/api/v1/admin/sagas", "/api/super-admin/sagas"})`; `@GetMapping("/metrics")`; `@GetMapping`; `@GetMapping("/{sagaId}")`; `@PostMapping("/{sagaId}/retry")`; `@PostMapping("/{sagaId}/cancel")`; `@PostMapping("/{sagaId}/compensate")`
- **SuperAdminRevenueAnalyticsController.java** — `@RequestMapping("/api/super-admin/billing/analytics")`; `@GetMapping({"/summary", "/overview"})`; `@GetMapping("/trends")`; `@GetMapping("/by-plan")`; `@GetMapping("/by-interval")`; `@GetMapping("/by-segment")`; `@GetMapping("/drilldown")`; `@GetMapping("/snapshots")`
- **SuperAdminRetentionAnalyticsController.java** — `@RequestMapping("/api/super-admin/billing/retention")`; `@GetMapping({"/summary", "/overview"})`; `@GetMapping("/cohorts")`; `@GetMapping("/renewals")`; `@GetMapping("/by-plan")`; `@GetMapping("/by-segment")`; `@GetMapping("/drilldown")`; `@GetMapping("/snapshots")`
- **SuperAdminOutboxController.java** — `@RequestMapping({"/api/v1/billing/admin/outbox", "/api/billing/admin/outbox", "/api/v1/admin/outbox", "/api/super-admin/outbox"})`; `@GetMapping("/metrics")`; `@GetMapping("/events")`; `@GetMapping("/events/{eventId}")`; `@PostMapping("/events/{eventId}/retry")`; `@PostMapping("/events/{eventId}/replay")`; `@PostMapping("/publish-pending")`; `@PostMapping("/recover-stale-leases")`
- **SuperAdminObservabilityAndResilienceController.java** — `@RequestMapping({"/api/v1/admin/observability", "/api/super-admin/observability"})`; `@GetMapping("/slos")`; `@GetMapping("/circuits")`; `@PostMapping("/circuits/{targetService}/reset")`; `@GetMapping("/benchmarks")`; `@PostMapping("/benchmarks/run")`
- **SuperAdminModerationController.java** — `@RequestMapping("/api/super-admin/moderation")`; `@GetMapping("/overview")`; `@GetMapping("/reports")`; `@GetMapping("/reports/{id}")`; `@PatchMapping("/reports/{id}")`; `@GetMapping("/stats")`; `@GetMapping("/settings")`; `@PutMapping("/settings")`
- **SuperAdminMigrationRecoveryController.java** — `@RequestMapping({"/api/v1/admin/migrations", "/api/super-admin/migrations"})`; `@GetMapping`; `@GetMapping("/{migrationId}")`; `@PostMapping("/{migrationId}/resume")`; `@PostMapping("/{migrationId}/manual-review")`; `@PostMapping("/{migrationId}/rollback")`; `@GetMapping("/data-ownership/tables")`; `@GetMapping("/data-ownership/domains")`
- **SuperAdminController.java** — `@RequestMapping("/api/super-admin")`; `@GetMapping("/verifications")`; `@GetMapping("/verifications/{companyId}")`; `@PostMapping("/verifications/{companyId}/action")`; `@GetMapping("/verifications/{companyId}/events")`; `@GetMapping("/analytics/overview")`; `@GetMapping("/jobs/dashboard")`; `@GetMapping("/jobs/stats")`
- **SuperAdminBillingController.java** — `@RequestMapping({"/api/super-admin/billing", "/api/admin/billing", "/api/app/admin/billing"})`; `@GetMapping("/monitoring/metrics")`; `@GetMapping("/architecture-status")`; `@GetMapping({"/overview", "/stats"})`; `@GetMapping("/active-subscription")`; `@GetMapping("/plans")`; `@PostMapping("/plans")`; `@DeleteMapping("/plans/{id}")`
- **ControlledPlanPublishingController.java** — `@RequestMapping("/api/super-admin/billing/publishing")`; `@GetMapping("/overview")`; `@PostMapping("/plans/{versionId}/validate")`; `@GetMapping("/plans/{draftVersionId}/diff")`; `@PostMapping("/plans/{versionId}/submit-approval")`; `@PostMapping("/plans/{versionId}/approve")`; `@PostMapping("/plans/{versionId}/reject")`; `@PostMapping("/plans/{versionId}/schedule")`
- **CanonicalPlatformGovernanceController.java** — `@RequestMapping({"/api/v1/admin/platform", "/api/super-admin/governance"})`; `@GetMapping("/settings")`; `@PutMapping("/settings")`; `@PostMapping("/settings")`; `@GetMapping("/maintenance")`; `@PostMapping("/maintenance/toggle")`; `@PostMapping("/operations/run")`; `@GetMapping("/operations")`
- **CanonicalAuditController.java** — `@RequestMapping({"/api/v1/audit/events", "/api/super-admin/audit-events"})`; `@GetMapping`; `@GetMapping("/{id}")`; `@GetMapping("/ref/{eventRef}")`; `@GetMapping("/stats")`; `@GetMapping("/integrity/verify")`; `@PostMapping("/export")`; `@GetMapping("/correlations/{correlationId}")`
- **ApiIntegrationsController.java** — `@RequestMapping({"/api/super-admin/integrations", "/api/admin/integrations", "/api/app/admin/integrations"})`; `@GetMapping`; `@PutMapping("/google-oauth")`; `@PostMapping("/google-oauth/toggle")`; `@PutMapping("/database")`; `@PostMapping("/database/test")`; `@PutMapping("/smtp")`; `@PostMapping("/smtp/test")`
- **ApiDocsController.java** — `@RequestMapping({"/api/super-admin/docs", "/api/super-admin/api-docs"})`; `@GetMapping`; `@GetMapping("/stats")`; `@GetMapping("/activity")`; `@GetMapping("/{id}")`; `@GetMapping("/openapi")`
- **SuperAdminOperationsController.java** — `@RequestMapping({"/api/v1/admin/operations", "/api/super-admin/operations"})`; `@GetMapping("/summary")`; `@GetMapping("/privileged-access/roles")`; `@PostMapping("/emergency-controls/toggle")`; `@GetMapping("/incidents")`; `@GetMapping("/incidents/{incidentId}")`; `@PostMapping("/incidents")`; `@PutMapping("/incidents/{incidentId}/status")`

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

This flow shows how a typical operation in the Superadmin feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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