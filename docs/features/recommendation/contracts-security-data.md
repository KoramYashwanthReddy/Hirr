# Recommendation contracts, security, and data

## Controller and route inventory

- **RecommendationCacheOperationsController.java** — `@RequestMapping("/api/v1/recommendations/cache")`; `@GetMapping("/metrics")`; `@PostMapping("/metrics/reset")`; `@PostMapping("/clear")`; `@GetMapping("/validate-key")`
- **CareerIntelligenceController.java** — `@RequestMapping("/api/v1/recommendations/career-intelligence")`; `@GetMapping("/me")`; `@GetMapping("/skills")`; `@PostMapping("/skills")`; `@PutMapping("/skills/{id}")`; `@DeleteMapping("/skills/{id}")`; `@GetMapping("/jobs/{jobId}/match")`
- **CandidateNextActionController.java** — `@RequestMapping("/api/v1/recommendations/candidate")`; `@GetMapping("/next-actions")`; `@GetMapping("/insights")`; `@GetMapping("/applications/next-steps")`; `@PostMapping("/match/evaluate")`
- **CandidateJobMatchingController.java** — `@RequestMapping({"/api/v1/recommendations", "/api/recommendations"})`; `@GetMapping({"/match/jobs/{jobId}", "/jobs/{jobId}/match"})`; `@GetMapping({"/match/jobs/{jobId}/skills-gap", "/jobs/{jobId}/skills-gap"})`; `@GetMapping("/match/jobs")`; `@GetMapping("/match/jobs/{jobId}/candidates")`; `@GetMapping("/match/jobs/{jobId}/candidates/{candidateId}")`; `@GetMapping({"/match/jobs/{jobId}/explanation", "/jobs/{jobId}/match/explanation"})`; `@GetMapping("/match/jobs/{jobId}/candidates/{candidateId}/explanation")`
- **CandidateDiscoveryController.java** — `@RequestMapping("/api/v1/recommendations/candidates")`; `@GetMapping`; `@GetMapping("/context")`; `@GetMapping("/{candidateId}")`; `@PostMapping("/{candidateId}/dismiss")`; `@DeleteMapping("/{candidateId}/dismiss")`; `@PostMapping("/{candidateId}/save")`; `@DeleteMapping("/{candidateId}/save")`
- **InterviewPrepRecommendationController.java** — `@RequestMapping("/api/v1/recommendations/interview-prep")`; `@GetMapping`; `@GetMapping("/interviews/{interviewId}")`; `@GetMapping("/overview")`; `@PatchMapping("/interviews/{interviewId}/checklist")`; `@PostMapping("/{recommendationId}/dismiss")`; `@GetMapping("/hiring-manager")`
- **HiringActionRecommendationController.java** — `@RequestMapping("/api/v1/recommendations/hiring-actions")`; `@GetMapping`; `@GetMapping("/overview")`; `@GetMapping("/{actionId}")`; `@PostMapping("/{actionId}/dismiss")`; `@PostMapping("/{actionId}/start")`; `@GetMapping("/tasks")`; `@PostMapping("/tasks")`
- **RecommendationConfigController.java** — `@RequestMapping("/api/v1/recommendations/config")`; `@GetMapping`; `@PutMapping("/global")`; `@GetMapping("/tenant/{companyId}")`; `@PutMapping("/tenant/{companyId}")`; `@GetMapping("/feature-flags")`
- **RecommendationDiversityController.java** — `@RequestMapping("/api/v1/recommendations/diversity")`; `@PostMapping("/filter")`; `@GetMapping("/config")`; `@PutMapping("/config")`; `@PostMapping("/cache/clear")`
- **RecommendationGovernanceController.java** — `@RequestMapping("/api/v1/recommendations/governance")`; `@GetMapping("/metrics")`; `@PostMapping("/evaluations/run")`; `@GetMapping("/evaluations")`; `@GetMapping("/evaluations/{evaluationId}")`; `@GetMapping("/findings")`; `@GetMapping("/findings/{findingId}")`; `@PutMapping("/findings/{findingId}/review")`
- **RecommendationIntegrationController.java** — `@RequestMapping("/api/v1/recommendations/unified")`; `@GetMapping("/feed")`; `@GetMapping("/overview")`; `@GetMapping("/hiring-manager")`; `@GetMapping("/interviewer")`; `@GetMapping("/company/{companyId}")`; `@GetMapping("/company/{companyId}/intelligence")`; `@GetMapping("/company/intelligence")`
- **RecommendationSchedulerOperationsController.java** — `@RequestMapping("/api/v1/recommendations/tasks")`; `@GetMapping("/metrics")`; `@GetMapping("/{taskId}")`; `@PostMapping("/enqueue")`; `@PostMapping("/{taskId}/cancel")`; `@PostMapping("/{taskId}/retry")`; `@GetMapping("/failed")`; `@GetMapping("/user/{userId}")`
- **RecommendationAnalyticsController.java** — `@RequestMapping("/api/v1/recommendations/analytics")`; `@GetMapping("/overview")`; `@GetMapping("/engagement")`; `@GetMapping("/outcomes")`; `@GetMapping("/quality")`; `@GetMapping("/performance")`; `@GetMapping("/comparison")`; `@GetMapping("/catalog")`
- **RecommendationEventOperationsController.java** — `@RequestMapping("/api/v1/recommendations/events")`; `@PostMapping("/refresh")`; `@GetMapping("/metrics")`; `@PostMapping("/simulate")`
- **RecommendationExplainabilityController.java** — `@RequestMapping("/api/v1/recommendations/explain")`; `@GetMapping`; `@PostMapping("/evaluate")`; `@PostMapping("/candidate-match")`; `@GetMapping("/factors")`; `@PostMapping("/cache/clear")`
- **RecommendationFeedbackController.java** — `@RequestMapping("/api/v1/recommendations/feedback")`; `@PostMapping`; `@PostMapping("/dismiss")`; `@PostMapping("/restore")`; `@GetMapping("/status/{category}/{targetId}")`; `@GetMapping("/suppressed")`; `@GetMapping`; `@DeleteMapping("/{category}/{targetId}")`
- **RecommendationFeedController.java** — `@RequestMapping("/api/v1/recommendations")`; `@GetMapping("/jobs")`; `@GetMapping("/jobs/{jobId:[0-9]+}")`; `@PostMapping("/jobs/{jobId:[0-9]+}/feedback")`; `@PostMapping("/jobs/{jobId}/save")`; `@DeleteMapping("/jobs/{jobId}/save")`; `@GetMapping("/jobs/saved")`; `@GetMapping("/jobs/{jobId}/similar")`
- **UserInterestProfileController.java** — `@RequestMapping("/api/v1/recommendations/profile")`; `@GetMapping("/me")`; `@GetMapping("/intent")`; `@PostMapping("/refresh")`
- **RecommendationRankingController.java** — `@RequestMapping("/api/v1/recommendations/ranking")`; `@PostMapping("/evaluate")`; `@GetMapping("/config")`; `@PutMapping("/config")`; `@GetMapping("/strategies")`; `@PostMapping("/cache/clear")`
- **TalentPoolRecommendationController.java** — `@RequestMapping("/api/v1/recommendations/talent-pools")`; `@GetMapping`; `@GetMapping("/{poolId}")`; `@GetMapping("/candidates")`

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

  - `RecommendationFeedbackServiceImpl.java`

### Boundary flow

1. Authenticate the caller or verify the inbound provider/event before loading protected state.
2. Check role, tenant, consent, and ownership before reading or mutating data.
3. Validate payload version, expected state, and idempotency before accepting side effects.
4. Persist business state with its audit, outbox, or checkpoint at the correct transaction boundary.
5. Invoke configured adapters with scoped credentials, bounded timeouts, and redacted diagnostics.
6. Return a safe result and correlation ID; make retryable failures recoverable without duplicate effects.

For inbound webhooks, verify signature and timestamp before persisting event ID and applying the domain transition. For outbound providers, retrieve credentials server-side and never return them to the browser.


## Request, security, and data flow

This flow shows how a typical operation in the Recommendation feature crosses the API boundary. Endpoint-specific permissions and persistence rules are listed above.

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