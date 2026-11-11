# Billing contracts, security, and data

## Controller and route inventory

- **WorkspaceUsageController.java** — `@RequestMapping("/api/v1/workspace")`; `@GetMapping("/usage")`; `@GetMapping("/usage/{featureCode}")`; `@PostMapping("/usage/{featureCode}/consume")`; `@GetMapping("/features/evaluate")`
- **SuperAdminBillingAuditController.java** — `@RequestMapping({"/api/v1/admin/billing/audit", "/api/super-admin/billing/audit-trail"})`; `@GetMapping("/metrics")`; `@GetMapping`; `@GetMapping("/{eventId}")`; `@GetMapping("/resources/{resourceType}/{resourceId}")`; `@PostMapping("/integrity/verify")`; `@GetMapping("/integrity/verification-runs")`; `@GetMapping("/integrity/verification-runs/{runId}")`
- **SuperAdminCacheController.java** — `@RequestMapping("/api/v1/admin/cache")`; `@GetMapping("/metrics")`; `@GetMapping("/policies")`; `@PostMapping("/refresh/plans")`; `@PostMapping("/invalidate/{category}")`; `@GetMapping("/diagnostics")`; `@PostMapping("/metrics/reset")`
- **BillingObservabilityController.java** — `@RequestMapping("/api/v1/billing/observability")`; `@GetMapping("/summary")`; `@GetMapping("/health")`; `@GetMapping("/alerts")`; `@GetMapping("/queue-backlog")`; `@GetMapping("/cache-consistency")`
- **SuperAdminConcurrencyDiagnosticsController.java** — `@RequestMapping("/api/v1/admin/concurrency-diagnostics")`; `@GetMapping("/metrics")`; `@GetMapping("/recent-conflicts")`; `@PostMapping("/reset")`
- **CheckoutCustomerController.java** — `@RequestMapping("/api/v1/billing/checkouts")`; `@PostMapping("/preview")`; `@PostMapping`; `@GetMapping("/{checkoutReference}/confirmation")`; `@GetMapping("/{checkoutReference}")`; `@PostMapping("/{checkoutReference}/payment")`; `@PostMapping("/{checkoutReference}/complete")`; `@PostMapping("/{checkoutReference}/cancel")`
- **CheckoutAdminController.java** — `@RequestMapping({"/api/v1/admin/billing/checkouts", "/api/super-admin/billing/checkouts"})`; `@GetMapping`; `@GetMapping("/{id}")`; `@PostMapping("/expire-sweeper")`; `@PostMapping("/{id}/expire")`
- **SubscriptionPublicCatalogController.java** — `@RequestMapping("/api/v1/subscription/catalog")`; `@GetMapping("/features")`; `@GetMapping("/features/{featureKey}")`
- **SubscriptionFeatureCatalogController.java** — `@RequestMapping({"/api/v1/superadmin/subscription/catalog", "/api/super-admin/subscription/catalog"})`; `@GetMapping("/features")`; `@GetMapping("/features/{featureKey}")`; `@PostMapping("/features")`; `@PatchMapping("/features/{featureKey}/status")`; `@DeleteMapping("/features/{featureKey}")`; `@PostMapping("/validate-config")`; `@GetMapping("/metrics")`
- **SuperAdminSecretsController.java** — `@RequestMapping("/api/v1/admin/security/secrets")`; `@GetMapping("/inventory")`; `@PostMapping("/validate")`; `@PostMapping("/rotate")`; `@PostMapping("/redact-preview")`; `@GetMapping("/rotation-history")`
- **FeatureMatrixController.java** — `@RequestMapping("/api/v1/billing/matrix")`; `@GetMapping`; `@GetMapping("/audience/{audience}")`; `@GetMapping("/features/{featureCode}")`; `@GetMapping("/role/{role}")`; `@GetMapping("/evaluate")`
- **RecruitmentEntitlementEnforcementController.java** — `@PostMapping("/api/v1/entitlements/enforce/check")`; `@PostMapping("/api/v1/entitlements/enforce/reserve")`; `@PostMapping("/api/v1/entitlements/enforce/commit")`; `@PostMapping("/api/v1/entitlements/enforce/release")`; `@GetMapping("/api/v1/entitlements/enforce/usage")`; `@PostMapping("/api/v1/superadmin/entitlements/reconcile")`; `@GetMapping("/internal/v1/entitlements/enforce/check/{companyId}/{featureKey}")`
- **TransactionCustomerController.java** — `@RequestMapping("/api/v1/billing/customer")`; `@GetMapping("/transactions")`; `@GetMapping("/transactions/{transactionId}")`; `@GetMapping("/overview")`
- **TaxCustomerController.java** — `@RequestMapping("/api/v1/billing/customer/tax")`; `@GetMapping("/profile")`; `@PutMapping("/profile")`; `@PostMapping("/verify")`; `@PostMapping("/preview")`
- **TaxAdminController.java** — `@RequestMapping("/api/v1/billing/admin/tax")`; `@GetMapping("/jurisdictions")`; `@GetMapping("/jurisdictions/{code}")`; `@PostMapping("/jurisdictions")`; `@PutMapping("/jurisdictions/{id}")`; `@GetMapping("/rules")`; `@GetMapping("/rules/{id}")`; `@PostMapping("/rules")`
- **SuperAdminUsagePeriodController.java** — `@RequestMapping({"/api/v1/billing/admin/usage", "/api/super-admin/billing/usage"})`; `@PostMapping("/periods/close")`; `@PostMapping("/periods/{periodId}/recalculate")`; `@GetMapping("/periods/{periodId}/preview")`; `@GetMapping("/periods/{periodId}")`; `@GetMapping("/accounts/{billingAccountId}/periods")`; `@GetMapping("/overages")`; `@PostMapping("/overages/{overageId}/approve")`
- **SuperAdminUsageController.java** — `@RequestMapping({"/api/v1/billing/admin/usage", "/api/super-admin/billing/usage"})`; `@GetMapping("/metrics")`; `@PostMapping("/metrics")`; `@GetMapping("/accounts/{billingAccountId}")`; `@GetMapping("/events")`; `@PostMapping("/adjustments")`; `@GetMapping("/stats")`; `@PostMapping("/record-event")`
- **SuperAdminSeatController.java** — `@RequestMapping({"/api/v1/billing/admin/seats", "/api/super-admin/billing/seats"})`; `@GetMapping("/directory")`; `@GetMapping("/company/{companyId}")`; `@PostMapping("/company/{companyId}/adjust-limit")`
- **SuperAdminQuotaController.java** — `@RequestMapping({"/api/v1/billing/admin/quotas", "/api/super-admin/billing/quotas"})`; `@GetMapping("/policies")`; `@PostMapping("/policies")`; `@GetMapping("/accounts/{billingAccountId}")`; `@GetMapping("/reservations")`; `@PostMapping("/reservations/{reservationId}/release")`; `@PostMapping("/reservations/cleanup")`; `@GetMapping("/stats")`
- **SuperAdminBillingSecurityIncidentController.java** — `@RequestMapping({"/api/v1/billing/admin/security", "/api/super-admin/billing/security"})`; `@GetMapping("/incidents")`; `@GetMapping("/incidents/{incidentId}")`; `@PatchMapping("/incidents/{incidentId}/status")`; `@GetMapping("/restrictions")`; `@PostMapping("/restrictions")`; `@DeleteMapping("/restrictions/{restrictionId}")`; `@GetMapping("/metrics")`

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

  - `PaymentOrchestrationServiceImpl.java`
  - `DiscrepancyDetectionServiceImpl.java`
  - `DunningCustomerController.java`
  - `PaymentOrchestrationServiceImpl.java`
  - `PaymentOrderRequest.java`
  - `PaymentOrderResult.java`

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.


## Request, security, and data flow

This flow shows how a typical operation in the Billing feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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