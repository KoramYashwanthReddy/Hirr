# Module 108 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/resilience-patterns-timeouts-circuit-breakers-catalog.json`
```json
{
  "module": "MODULE_108_RESILIENCE_PATTERNS_TIMEOUTS_CIRCUIT_BREAKERS_FAILURE_ISOLATION",
  "phase": "PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE",
  "title": "Resilience Patterns, Timeouts, Circuit Breakers & Failure Isolation",
  "version": "1.0.0",
  "domains": [
    {
      "domainKey": "TIMEOUT_GOVERNANCE",
      "name": "Bounded Timeout Governance & Deadline Budgets",
      "description": "Applies bounded connection and response timeouts across HTTP, database, cache, and background workers with total operation deadline budgets."
    },
    {
      "domainKey": "CIRCUIT_BREAKER_ORCHESTRATION",
      "name": "Circuit Breaker State Machine & Lifecycle Management",
      "description": "Orchestrates CLOSED, OPEN, and HALF_OPEN states with failure-rate thresholds, slow-call thresholds, open-state wait durations, and controlled probe calls."
    },
    {
      "domainKey": "BOUNDED_RETRY_ENGINE",
      "name": "Bounded Retry Engine & Thundering Herd Prevention",
      "description": "Executes exponential backoff with full jitter for safe, idempotent operations while strictly preventing retries on non-idempotent or auth mutations."
    },
    {
      "domainKey": "BULKHEAD_FAILURE_ISOLATION",
      "name": "Bulkhead Concurrency & Resource Isolation",
      "description": "Isolates scarce thread pools, database connections, and worker queues using semaphore bulkheads to prevent slow dependencies from exhausting system capacity."
    },
    {
      "domainKey": "CONTROLLED_FALLBACKS",
      "name": "Controlled Fallbacks & Graceful Degradation",
      "description": "Provides verified safe fallback mechanisms (stale cache, partial results, durable queuing) while strictly prohibiting fabricated auth or financial outcomes."
    },
    {
      "domainKey": "FAILURE_CLASSIFICATION",
      "name": "Unified Failure Classification & Diagnostics",
      "description": "Categorizes failures into connection timeouts, response timeouts, circuit open, bulkhead full, retry exhausted, and rate-limited error taxonomy."
    },
    {
      "domainKey": "RESILIENCE_OPERATIONS_CONSOLE",
      "name": "SRE Resilience Operations & Policy Governance",
      "description": "Delivers real-time operational status dashboards, manual circuit trip/reset controls with audit logs, and dynamic policy governance."
    }
  ],
  "invariants": [
    {
      "id": "INV-RES-01",
      "name": "Bounded Outbound Timeouts & Deadline Budgets",
      "description": "All outbound network, database, and cache operations must enforce bounded connect/read timeouts (<=3000ms by default) within an overall deadline budget."
    },
    {
      "id": "INV-RES-02",
      "name": "Deterministic Circuit State Progression",
      "description": "Circuits transition strictly from CLOSED to OPEN when failure or slow-call thresholds are reached, to HALF_OPEN after wait duration, and back to CLOSED only upon successful trial probes."
    },
    {
      "id": "INV-RES-03",
      "name": "Non-Idempotent Operation Retry Prevention",
      "description": "Mutating non-idempotent operations (POST, billing charges, ticket mutations) must NEVER be automatically retried without an authoritative idempotency key."
    },
    {
      "id": "INV-RES-04",
      "name": "Safe Degradation & Non-Fabricated Results",
      "description": "Fallbacks must never fabricate authentication approval, payment confirmation, or bypass tenant isolation checks; degraded reads must be explicitly flagged."
    },
    {
      "id": "INV-RES-05",
      "name": "Bulkhead Concurrency Saturation Protection",
      "description": "Per-dependency concurrency limits must fail fast with BulkheadFullException rather than blocking indefinitely or exhausting global worker threads."
    },
    {
      "id": "INV-RES-06",
      "name": "Low-Cardinality Resilience Telemetry",
      "description": "Resilience metrics and structured logs must record bounded dimension labels (dependencyId, operationCategory, outcome, failureType) without user PII or dynamic query strings."
    },
    {
      "id": "INV-RES-07",
      "name": "Auditor Zero-Mutation Guard",
      "description": "Auditor roles (ROLE_SUPPORT_AUDITOR, ROLE_SUPPORT_QUALITY_AUDITOR) are granted read-only visibility into resilience metrics and logs, but are strictly prohibited from resetting/tripping circuits or altering policies."
    },
    {
      "id": "INV-RES-08",
      "name": "Resilience Lifecycle Audit Trail",
      "description": "All circuit transitions, manual operational interventions (trips, resets), retry exhaustion events, and fallback activations must be recorded in an immutable audit log with correlation IDs."
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_22__resilience_patterns_timeouts_circuit_breakers.sql` (tables: support_resilience_policies, support_resilience_circuit_states, support_resilience_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/resilience/controller/SupportResilienceController.java`
  - Endpoints: /api/v1/support/resilience/api/v1/support/resilience, /api/v1/support/resilience/catalog, /api/v1/support/resilience/dashboard/summary, /api/v1/support/resilience/circuits, /api/v1/support/resilience/circuits/{dependencyId}, /api/v1/support/resilience/circuits/{dependencyId}/trip, /api/v1/support/resilience/circuits/{dependencyId}/reset, /api/v1/support/resilience/policies, /api/v1/support/resilience/policies/{policyId}, /api/v1/support/resilience/events, /api/v1/support/resilience/policies/{policyId}/simulate
  - Methods: getCatalog, getDashboardSummary, getCircuits, getCircuit, tripCircuit, resetCircuit, getPolicies, getPolicy, createPolicy, updatePolicy, getEvents, simulate
- `src/main/java/com/hyrrapp/common/resilience/entity/SupportResilienceCircuitStateEntity.java`
- `src/main/java/com/hyrrapp/common/resilience/entity/SupportResilienceEventEntity.java`
- `src/main/java/com/hyrrapp/common/resilience/entity/SupportResiliencePolicyEntity.java`
- `src/main/java/com/hyrrapp/common/resilience/repository/SupportResilienceCircuitStateRepository.java`
- `src/main/java/com/hyrrapp/common/resilience/repository/SupportResilienceEventRepository.java`
- `src/main/java/com/hyrrapp/common/resilience/repository/SupportResiliencePolicyRepository.java`
- `src/main/java/com/hyrrapp/common/resilience/service/impl/SupportResilienceManagementServiceImpl.java`
  - Methods: getCatalog, getDashboardSummary, getAllCircuitStates, getCircuitState, tripCircuit, resetCircuit, getAllPolicies, getPolicy, createPolicy, updatePolicy, getRecentEvents, simulateExecution
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
