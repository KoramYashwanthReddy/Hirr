# HirrApp Module 108 — Resilience Patterns, Timeouts, Circuit Breakers & Failure Isolation
## Technical Implementation Map & Architecture Governance

---

### 1. Mandatory Repository Audit Matrix

| Area | Existing Capability | Verified Gap | Implementation Decision |
| :--- | :--- | :--- | :--- |
| **HTTP Timeouts** | `InternalRestClientFactory` with fixed connect/read timeouts | Lacks dynamic per-dependency policy management and total deadline budget enforcement | Enhance with `SupportResiliencePolicy` mapping and bounded timeout budgets (`INV-RES-01`) |
| **Database Timeouts** | Default HikariCP connection acquisition timeouts | Queries can block under locks; lacks query timeout policy coordination | Add transaction and query timeout guidelines integrated into resilience policies |
| **Redis Timeouts** | Basic connection timeout in `RedisConfig` | Cache failures could cause stampedes; no structured cache degradation fallback | Implement structured stale-cache fallback and fail-fast for authoritative cache operations |
| **Circuit Breakers** | In-memory `CircuitBreaker` and `CircuitBreakerRegistry` (Module 06) | Lacks persistence of policies, runtime dashboard API, manual SRE trip/reset, and audit trail | Integrate `CircuitBreakerRegistry` with Module 108 persistence, REST API, and SRE console (`INV-RES-02`) |
| **Retry Policies** | `RetryPolicy` with exponential backoff & full jitter (Module 06) | Lacks runtime policy configuration, persistent definitions, and strict financial guards | Enforce strict non-idempotent operation guards (`INV-RES-03`) and deadline-aware attempts |
| **Bulkheads** | `Bulkhead` semaphore primitive (Module 06) | Lacks dynamic limit tuning, metrics exposure, and per-dependency concurrency control | Expose bulkhead metrics, track available permits, and enforce bounded queues (`INV-RES-05`) |
| **Failure Classification** | Generic `InternalServiceException` | No standardized taxonomy for timeouts, circuit opens, rate limits, and server 5xx errors | Implement `ResilienceFailureType` enum and unified error translation |
| **Fallback Behavior** | Ad-hoc fallback lambdas | No validation of fallback safety or degradation indicators | Implement `ResilienceFallbackStatus` and strict prohibition of fake auth or financial confirms (`INV-RES-04`) |
| **Resilience Metrics** | `InternalCommunicationMetrics` | Lacks unified resilience metrics (timeouts, rejections, fallbacks) on low-cardinality tags | Register Micrometer counters and timers with bounded tags (`INV-RES-06`) |
| **Resilience Events** | Basic log messages | No persistent audit table for circuit transitions, manual overrides, and retry exhaustion | Create `support_resilience_events` table and audit logging with correlation IDs (`INV-RES-08`) |
| **Operational UI** | None | No administrative SRE resilience console | Create `frontend/app/support-resilience/` console with real-time health, controls, and timeline |
| **Authorization** | `SupportSecurityEvaluator` | Lacks resilience-specific RBAC methods and Auditor Zero-Mutation Guard | Implement `canViewResilienceDashboard`, `canManageResiliencePolicies`, and auditor block (`INV-RES-07`) |
| **Automated Tests** | Basic Module 06 communication tests | No end-to-end integration or acceptance suite for Module 108 | Create `Module108ResilienceManagementTest.java` and `module108-resilience.test.mjs` |

---

### 2. Core Architectural Invariants (`INV-RES-01` to `INV-RES-08`)

1. **INV-RES-01 (Bounded Outbound Timeouts & Deadline Budgets)**: All outbound operations must enforce connect and read timeouts bounded to $\le 3000\,\text{ms}$ by default, subject to an overall operation deadline budget.
2. **INV-RES-02 (Deterministic Circuit State Progression)**: State transitions follow `CLOSED` $\to$ `OPEN` $\to$ `HALF_OPEN` $\to$ `CLOSED`. Any probe failure in `HALF_OPEN` trips immediately back to `OPEN`.
3. **INV-RES-03 (Non-Idempotent Operation Retry Prevention)**: Non-idempotent HTTP methods (`POST`, `PATCH`) or state mutations (financial billing, ticket creations) must never be automatically retried without an authoritative idempotency key.
4. **INV-RES-04 (Safe Degradation & Non-Fabricated Results)**: Fallbacks must never fabricate positive authentication, successful payment confirmation, or bypass multi-tenant security boundaries. Degraded responses must clearly indicate partial/stale status.
5. **INV-RES-05 (Bulkhead Concurrency Saturation Protection)**: Semaphore limits isolate dependency starvation. When all permits are exhausted, requests fail fast with `BulkheadFullException` rather than blocking indefinitely.
6. **INV-RES-06 (Low-Cardinality Resilience Telemetry)**: Metric tags and structured logs must record low-cardinality dimensions (`dependencyId`, `operationCategory`, `outcome`, `failureType`), never leaking customer PII or dynamic query parameters.
7. **INV-RES-07 (Auditor Zero-Mutation Guard)**: Support auditors (`ROLE_SUPPORT_AUDITOR`, `ROLE_SUPPORT_QUALITY_AUDITOR`) retain read-only visibility into resilience metrics, policies, and event timelines; all operational mutations (trip, reset, policy edit) are rejected.
8. **INV-RES-08 (Resilience Lifecycle Audit Trail)**: All circuit transitions, manual overrides, retry exhaustion events, and fallback activations are recorded in `support_resilience_events` with trace correlation IDs.

---

### 3. Database Schema Design (Flyway Migration V295_22)

- `support_resilience_policies`: Persists configurable timeout, retry, circuit breaker, and bulkhead limits per dependency and operation category.
- `support_resilience_circuit_states`: Tracks real-time circuit state, failure counts, slow call rates, and manual administrative overrides.
- `support_resilience_events`: Immutable audit trail recording state transitions, timeouts, rejections, and fallback activations.

