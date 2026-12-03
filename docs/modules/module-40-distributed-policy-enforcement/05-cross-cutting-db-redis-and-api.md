# 5. Cross-Cutting Enforcement, PostgreSQL, Redis, Outbox & API Contracts

## Internal Service, Async Worker, WebSocket, Search & Export Integration

```mermaid
flowchart LR
    GW["Internal Service / Gateway (/internal/v1/iam/enforcement/**)"] -->|HMAC / Service JWT + DelegatedUserContext| PEP["CanonicalPolicyEnforcementPoint"]
    WK["WorkerAuthorizationEnforcer"] -->|Execution-time Principal + Revision Revalidation| PEP
    WS["WebSocketAuthInterceptor"] -->|JWT Blacklist + CredentialVersion + Tenant Topic Check| Tenant["TenantAuthorizationService"]
    SR["SearchAndExportAuthorizationEnforcer"] -->|Query Tenant Scope + FieldAuthorizationEvaluator| PEP
```

- **Internal Service (`InternalEnforcementController` + `InternalServiceAuthorizer`):** Blocks confused-deputy escalation by rejecting requests where `DelegatedUserContext.userId` mismatches `authenticatedPrincipalId` or `InternalTenantContext` mismatches `tenantId`.
- **Async Workers & Event Consumers (`WorkerAuthorizationEnforcer`):** Validates approved worker identities, revalidates initiator eligibility at execution time (rejecting revoked/disabled users or stale enqueue revisions), deduplicates events via `ProcessingConsumerInboxRepository`, and enforces monotonic revision acceptance.
- **WebSocket (`WebSocketAuthInterceptor`):** Verifies JWT blacklist and `credentialVersion` on `CONNECT`, enforces tenant membership on `/topic/company.<id>.*` / `/topic/tenant.<id>.*` `SUBSCRIBE`, and authenticates + authorizes inbound `SEND` frames.
- **Search, File & Export (`SearchAndExportAuthorizationEnforcer`):** Authorizes query/export scopes and applies `FieldAuthorizationEvaluator` masking (`EMAIL`, `PHONE`, `FINANCIAL`) and `OMIT` for `SECRET` and unregistered fields.

## PostgreSQL (`V1_14__distributed_policy_enforcement.sql`) & Redis Isolation

- **12 Additive PostgreSQL Tables:** `iam_domain_adapters`, `iam_enforcement_points`, `iam_enforcement_mode_configs`, `iam_enforcement_mode_history`, `iam_policy_consumers`, `iam_policy_consumer_acks`, `iam_shadow_evaluations`, `iam_decision_comparisons`, `iam_enforcement_discrepancies`, `iam_discrepancy_audit`, `iam_security_revisions`, `iam_enforcement_verification_runs`.
- **Redis Namespaces (`EnforcementCacheService`):**
  - `hirr:authz:snapshot:` (immutable verified policy snapshots, TTL 300s)
  - `hirr:authz:decision:` (authoritative ALLOW decisions keyed by tenant, principal, org, resource, resourceRev, action, policyRev, compositeSecurityRev, evaluatorVer, adapterVer, mode, TTL 60s)
  - `hirr:authz:shadow:` & `hirr:authz:simulation:` (strictly isolated diagnostic caches, TTL 120s; throws `IllegalArgumentException` on attempted write to authoritative namespace).
  - On Redis outage (`!cacheService.isAvailable()`), `getVerifiedAuthoritativeDecision` returns `Optional.empty()` so stale ALLOWs are never served.

## Administrative & Internal API Namespaces

- `/api/v1/iam/enforcement/**` (`EnforcementController`)
- `/api/v1/iam/domain-adapters/**` (`DomainAdapterController`)
- `/api/v1/iam/policy-consumers/**` (`PolicyConsumerController`)
- `/api/v1/iam/decision-parity/**` (`DecisionParityController`)
- `/api/v1/iam/enforcement-discrepancies/**` (`EnforcementDiscrepancyController`)
- `/internal/v1/iam/enforcement/**` (`InternalEnforcementController`)
