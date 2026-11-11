# Integration contracts, security, and data

## Controller and route inventory

- **InboundWebhookController.java** — `@RequestMapping("/api/v1/integrations/webhooks/inbound")`; `@PostMapping("/{provider}")`; `@PostMapping("/instances/{instanceId}")`; `@GetMapping("/events")`; `@GetMapping("/events/{id}")`; `@PostMapping("/events/{id}/replay")`; `@GetMapping("/stats")`
- **IntegrationHealthController.java** — `@RequestMapping("/api/v1/integrations/health")`; `@GetMapping("/summary")`; `@GetMapping("/instances/{id}")`; `@PostMapping("/instances/{id}/check")`; `@GetMapping("/webhooks/{id}")`; `@GetMapping("/workflows")`; `@GetMapping("/eventbus")`; `@GetMapping("/alerts")`
- **SlackProductivityController.java** — `@RequestMapping("/api/v1/integrations/instances/{instanceId}/productivity/slack")`; `@GetMapping("/workspace")`; `@GetMapping("/channels")`
- **IntegrationCredentialVaultController.java** — `@RequestMapping("/api/v1/integrations/instances/{instanceId}/credentials")`; `@GetMapping`; `@PostMapping`; `@PostMapping("/rotate")`; `@PostMapping("/revoke")`; `@DeleteMapping`; `@PostMapping("/re-encrypt")`
- **IntegrationPermissionController.java** — `@RequestMapping("/api/v1/integrations/permissions")`; `@GetMapping("/definitions")`; `@GetMapping("/roles")`; `@PutMapping("/roles")`
- **IntegrationVersionController.java** — `@RequestMapping("/api/v1/integrations/environments/{envId}/versions")`; `@GetMapping`; `@GetMapping("/{configId}")`; `@PostMapping`; `@PostMapping("/{configId}/activate")`; `@PostMapping("/rollback")`; `@GetMapping("/compare")`; `@GetMapping("/{configId}/impact-analysis")`
- **IntegrationChangeApprovalController.java** — `@RequestMapping("/api/v1/integrations/environments/{envId}/changes")`; `@PostMapping("/{configId}/submit-review")`; `@PostMapping("/{configId}/decision")`; `@GetMapping("/pending")`; `@GetMapping("/{configId}/history")`
- **SynchronizationController.java** — `@RequestMapping("/api/v1/integrations/instances/{instanceId}/sync-runs")`; `@PostMapping public ResponseEntity<ApiResponse<SynchronizationRunDto>> create(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @Valid @RequestBody CreateSynchronizationRunRequest req) { return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Synchronization run queued", service.create(p, instanceId, req))); }`; `@GetMapping public ResponseEntity<ApiResponse<Page<SynchronizationRunDto>>> list(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @PageableDefault(size = 20) Pageable pageable) { return ResponseEntity.ok(ApiResponse.success("Synchronization runs retrieved", service.list(p, instanceId, pageable))); }`; `@GetMapping("/{runId}") public ResponseEntity<ApiResponse<SynchronizationRunDto>> get(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @PathVariable Long runId) { return ResponseEntity.ok(ApiResponse.success("Synchronization run retrieved", service.get(p, instanceId, runId))); }`; `@PostMapping("/{runId}/retry") public ResponseEntity<ApiResponse<SynchronizationRunDto>> retry(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @PathVariable Long runId) { return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Synchronization retry queued", service.retry(p, instanceId, runId))); }`; `@PostMapping("/{runId}/cancel") public ResponseEntity<ApiResponse<SynchronizationRunDto>> cancel(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @PathVariable Long runId) { return ResponseEntity.ok(ApiResponse.success("Synchronization run cancelled", service.cancel(p, instanceId, runId))); }`
- **IntegrationWizardController.java** — `@RequestMapping("/api/v1/integrations/wizard/sessions")`; `@PostMapping`; `@GetMapping("/{sessionId}")`; `@PutMapping("/{sessionId}/provider")`; `@PutMapping("/{sessionId}/scope")`; `@GetMapping("/{sessionId}/requirements")`; `@PutMapping("/{sessionId}/configuration")`; `@PostMapping("/{sessionId}/authorize")`
- **IntegrationResilienceController.java** — `@RequestMapping("/api/v1/integrations/resilience")`; `@GetMapping("/circuits")`; `@GetMapping("/circuits/{key}")`; `@PostMapping("/circuits/{key}/reset")`; `@PostMapping("/circuits/{key}/trip")`
- **IntegrationReadinessController.java** — `@RequestMapping("/api/v1/integrations/readiness")`; `@GetMapping("/overview")`; `@GetMapping("/findings")`; `@GetMapping("/matrix")`; `@GetMapping("/roadmap")`; `@PostMapping("/audit")`
- **IntegrationCoreController.java** — `@RequestMapping("/api/v1/integrations")`; `@GetMapping("/providers")`; `@GetMapping("/providers/{providerId}")`; `@GetMapping("/instances")`; `@GetMapping("/instances/{id}")`; `@PostMapping("/instances")`; `@PutMapping("/instances/{id}")`; `@PatchMapping("/instances/{id}")`
- **IntegrationCatalogController.java** — `@RequestMapping("/api/v1/integrations/catalog")`; `@GetMapping`; `@GetMapping("/{providerKey}")`; `@GetMapping("/categories")`; `@PostMapping`; `@PutMapping("/{providerKey}")`; `@PostMapping("/{providerKey}/status")`
- **IntegrationAdapterController.java** — `@RequestMapping("/api/v1/integrations/adapters")`; `@GetMapping`; `@GetMapping("/{providerId}")`; `@PostMapping("/{providerId}/validate-config")`; `@PostMapping("/{providerId}/test-connectivity")`
- **ImportHistoryController.java** — `@RequestMapping("/api/v1/integrations/instances/{instanceId}/sync-runs/{runId}")`; `@GetMapping("/import-items")`
- **IntegrationGovernanceController.java** — `@RequestMapping("/api/v1/integrations/governance")`; `@GetMapping("/summary")`; `@GetMapping("/audit-logs")`; `@GetMapping("/audit-logs/{id}")`; `@PostMapping("/audit-logs/{id}/legal-hold")`; `@PostMapping("/integrity/verify")`; `@GetMapping("/integrity/history")`; `@GetMapping("/security-events")`
- **IntegrationAnalyticsController.java** — `@RequestMapping("/api/v1/integrations/analytics")`; `@GetMapping("/overview")`; `@GetMapping("/timeseries")`; `@GetMapping("/webhooks")`; `@GetMapping("/workflows")`; `@GetMapping("/eventbus")`; `@GetMapping("/providers")`; `@GetMapping("/export")`
- **IntegrationAlertController.java** — `@RequestMapping("/api/v1/integrations/alerts")`; `@GetMapping("/metrics")`; `@GetMapping`; `@GetMapping("/{id}")`; `@PostMapping("/{id}/acknowledge")`; `@PostMapping("/{id}/resolve")`; `@GetMapping("/rules")`; `@PostMapping("/rules")`
- **IntegrationOAuthController.java** — `@RequestMapping("/api/v1/integrations/oauth")`; `@PostMapping("/initiate")`; `@GetMapping("/callback")`; `@PostMapping("/callback")`; `@GetMapping("/instances/{instanceId}/account")`; `@PostMapping("/instances/{instanceId}/refresh")`; `@PostMapping("/instances/{instanceId}/reauthorize")`; `@PostMapping("/instances/{instanceId}/disconnect")`
- **IntegrationConsentController.java** — `@RequestMapping("/api/v1/integrations/consents")`; `@PostMapping("/requests")`; `@GetMapping("/requests")`; `@GetMapping("/requests/{consentId}")`; `@PostMapping("/requests/{consentId}/approve")`; `@PostMapping("/requests/{consentId}/reject")`; `@PostMapping("/requests/{consentId}/revoke")`; `@PostMapping("/requests/{consentId}/renew")`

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

  - `IntegrationReadinessServiceImpl.java`
  - `SmtpRelayAdapter.java`

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.

## Integration-specific contract rules

- OAuth initiation requires an authenticated, authorized tenant context. State is expiring and single-use; PKCE is applied when the provider supports it.
- The callback validates state, provider, tenant binding, and transaction status before exchanging a code. Redirect targets come from trusted provider configuration.
- Client IDs/secrets and resulting access/refresh tokens remain server-side. Credential-vault access is scoped, encrypted, audited, and redacted.
- Consent scopes are explicit. Refresh, reauthorization, revocation, and disconnect update the external account/instance state.
- Sync operations must be in the provider adapter's supported-operation set. Active-run deduplication, durable run IDs, correlation IDs, and retryable statuses protect against duplicate work.
- Import records retain external IDs and conflict outcomes so repeated pages do not overwrite protected fields silently.
- Inbound webhooks verify authenticity and replay/idempotency before dispatch. Invalid or duplicate events must not mutate business state.
- Provider requests use destination controls, TLS, timeouts, rate limits, bounded retries, and response redaction.


## Request, security, and data flow

This flow shows how a typical operation in the Integration feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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