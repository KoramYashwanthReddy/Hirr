# 2. Prerequisite Verification & Targeted Remediation

## Verified Status of Previously Reported Defects

| Component | Baseline Observation | Status / Action in Module 40 |
|---|---|---|
| `RoleRegistryService` (Module 11) | Read-only compatibility registry reporting `NO_GO`, `productionActivationEnabled=false` | **Preserved NO_GO** — never bypassed; surfaced accurately in `EnforcementReadinessService`. |
| `PermissionRegistryService` (Module 12) | Read-only discovery reporting `NO_GO` | **Preserved NO_GO** — surfaced in Phase 08 readiness gate. |
| `PermissionConstraintService` (Module 18) | Reports `NO_GO` (`dependencyEnforcementEnabled=false`) | **Preserved NO_GO** — fail-closed default deny intact. |
| `GrantAuthorityService` (Module 24) | Fail-closed `PERSISTED_GRANT_BOUNDARY_AUTHORITY_UNAVAILABLE` | **Preserved NO_GO** — blocks direct grant activation until persisted boundary exists. |
| `EffectivePermissionService` (Module 23) | `PARTIAL` never produces candidate ALLOW; `enforcedOutcome` remains `DENY` | **Verified** — partial resolution cannot produce ALLOW. |
| `AccessAssignmentService` (Modules 22/25) | Requires active company membership + publishes `IAM_ASSIGNMENT_INVALIDATED` to outbox | **Verified** — revoke/suspend/expire increment `securityRevision`. |
| `TenantAuthorizationServiceImpl`, `TenantContextHolder`, `TenantContextFilter` | Global admin explicit-tenant bypass closed; `hasTenantRole()` returns `false` without membership; `TenantContextFilter` clears `ThreadLocal` + `MDC` and rejects strict routes | **Verified** via `TenantAuthorityRemediationTest` (9/9 passing). |
| `WebSocketAuthInterceptor` | Previously did not check `TokenBlacklistService`, `credentialVersion`, tenant destination isolation (`/topic/company.*`), or `StompCommand.SEND` | **Remediated** — added JWT blacklist check, `credentialVersion` check, tenant subscription verification, and inbound `SEND` authorization. |
| Module 37 `PolicyEvaluationEngine` | Lacked `not_equals`/`in`/`not_in`, `REQUIRE_ASSURANCE`, and active-release mode | **Extended** via `evaluateAuthoritative(...)` while preserving fail-closed `evaluate(...)`. |
| Module 38 `PolicyGovernanceService` | Used in-memory `HashMap`s despite `V1_13` DDL existing | **Integrated** via `PersistentPolicyGovernanceService` wired to `iam_policy_governance_*` JPA entities & transactional outbox. |
| Module 39 `PolicySimulationService` | Plain POJO without Spring visibility adapter | **Integrated** via `PolicySimulationSpringService` with tenant/admin visibility checks. |
