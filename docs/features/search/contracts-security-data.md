# Search contracts, security, and data

## Controller and route inventory

- **SearchZeroResultRecoveryController.java** — `@RequestMapping("/api/v1/search/zero-result-recovery")`; `@PostMapping("/analyze")`; `@PostMapping("/preview")`; `@PostMapping("/record-action")`; `@GetMapping("/config")`
- **SearchWorkspaceController.java** — `@RequestMapping("/api/v1/search/workspace")`; `@GetMapping("/overview")`; `@GetMapping("/collections")`; `@PostMapping("/collections")`; `@GetMapping("/collections/{collectionId}")`; `@PutMapping("/collections/{collectionId}")`; `@DeleteMapping("/collections/{collectionId}")`; `@PostMapping("/collections/{collectionId}/items")`
- **SearchTemplateController.java** — `@RequestMapping("/api/v1/search/templates")`; `@GetMapping`; `@PostMapping`; `@GetMapping("/{templateId}")`; `@PutMapping("/{templateId}")`; `@PostMapping("/{templateId}/duplicate")`; `@DeleteMapping("/{templateId}")`; `@PostMapping("/{templateId}/execute")`
- **SearchSuggestionController.java** — `@RequestMapping("/api/v1/search/suggestions")`; `@GetMapping("/query")`; `@GetMapping("/skills")`; `@GetMapping("/titles")`; `@GetMapping("/locations")`; `@GetMapping("/filters")`; `@GetMapping("/recent")`; `@PostMapping("/boolean-assistance")`
- **SearchReportController.java** — `@RequestMapping("/api/v1/search/reports")`; `@GetMapping`; `@GetMapping("/{reportId}")`; `@GetMapping("/{reportId}/download")`; `@DeleteMapping("/{reportId}")`; `@GetMapping("/audit")`
- **SearchQueryBuilderController.java** — `@RequestMapping("/api/v1/search/query-builder")`; `@GetMapping("/fields")`; `@PostMapping("/validate")`; `@PostMapping("/preview")`; `@PostMapping("/execute")`
- **SearchPreferencesController.java** — `@RequestMapping("/api/v1/search/preferences")`; `@GetMapping`; `@PutMapping`; `@PatchMapping("/category/{category}")`; `@DeleteMapping`; `@PostMapping("/toggle")`; `@PostMapping("/preview")`; `@GetMapping("/effective")`
- **SearchIntelligenceController.java** — `@RequestMapping("/api/v1/search")`; `@PostMapping("/skill-matching/evaluate")`; `@PostMapping("/skill-matching/batch")`; `@GetMapping("/skill-matching/synonyms")`; `@PostMapping("/eligibility/evaluate")`; `@PostMapping("/eligibility/batch")`; `@PostMapping("/eligibility/combined")`; `@GetMapping("/eligibility/levels")`
- **SearchHistoryController.java** — `@RequestMapping("/api/v1/search/history")`; `@GetMapping`; `@PostMapping`; `@GetMapping("/{executionId}")`; `@PostMapping("/{executionId}/re-execute")`; `@DeleteMapping("/{executionId}")`; `@DeleteMapping`; `@PostMapping("/prune")`
- **SearchHighlightController.java** — `@RequestMapping("/api/v1/search/highlighting")`; `@PostMapping("/snippets")`; `@PostMapping("/batch")`; `@GetMapping("/config")`
- **SearchExportController.java** — `@RequestMapping("/api/v1/search/exports")`; `@GetMapping("/fields")`; `@PostMapping("/preview")`; `@PostMapping`; `@GetMapping("/{jobId}")`; `@GetMapping`; `@PostMapping("/{jobId}/cancel")`
- **SearchDynamicFilterController.java** — `@RequestMapping("/api/v1/search/filters")`; `@GetMapping("/definitions")`; `@PostMapping("/validate")`; `@PostMapping("/preview")`; `@PostMapping("/execute")`; `@PostMapping("/facets")`
- **SavedSearchController.java** — `@RequestMapping("/api/v1/search/saved")`; `@GetMapping`; `@PostMapping`; `@GetMapping("/{id}")`; `@PutMapping("/{id}")`; `@PostMapping("/{id}/duplicate")`; `@DeleteMapping("/{id}")`; `@PostMapping("/{id}/execute")`
- **JobSearchController.java** — `@RequestMapping("/api/v1/jobs")`; `@GetMapping({"", "/search"})`; `@GetMapping("/search/filters")`; `@GetMapping("/search/suggestions")`; `@GetMapping("/{id:[0-9]+}")`; `@PostMapping("/{id:[0-9]+}/save")`; `@DeleteMapping("/{id:[0-9]+}/save")`; `@GetMapping("/saved")`
- **InterviewSearchController.java** — `@RequestMapping("/api/interviews/search")`; `@GetMapping`
- **GlobalSearchController.java** — `@RequestMapping("/api/search")`; `@GetMapping({"/global", "/admin", "/query"})`
- **CandidateSearchController.java** — `@RequestMapping("/api/v1/search")`; `@GetMapping`; `@GetMapping("/suggestions")`; `@GetMapping("/autocomplete")`; `@GetMapping("/query-suggestions")`; `@GetMapping("/popular")`; `@GetMapping("/facets")`; `@GetMapping("/recent")`
- **ApplicationSearchController.java** — `@RequestMapping("/api/applications/search")`; `@GetMapping`
- **SearchRankingExplainabilityController.java** — `@RequestMapping("/api/v1/search/ranking-explanation")`; `@PostMapping("/explain")`; `@PostMapping("/batch")`; `@GetMapping("/config")`
- **SearchAbuseProtectionController.java** — `@RequestMapping({"/api/v1/search/abuse", "/api/v1/search/admin/abuse", "/api/v1/search/governance/abuse"})`; `@GetMapping("/overview")`; `@GetMapping("/incidents")`; `@GetMapping("/restrictions")`; `@PostMapping("/restrictions")`; `@DeleteMapping("/restrictions/{id}")`; `@PostMapping("/validate-query")`; `@GetMapping("/config")`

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

This flow shows how a typical operation in the Search feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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