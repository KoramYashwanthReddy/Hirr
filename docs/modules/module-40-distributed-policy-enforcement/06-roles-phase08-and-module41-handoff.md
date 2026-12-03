# 6. Role Matrix, Phase 08 Verification & Module 41 Handoff

## Role-Specific Authority Matrix

| Role | Adapter & Mode Mutation | Diagnostic & Parity Read | Discrepancy Governance | Tenant Scope | Frontend Route |
|---|---|---|---|---|---|
| `SUPER_ADMIN` / `SYSTEM_ADMIN` / `ADMIN` | Full governed mutations (subject to parity/security gates) | Platform & tenant diagnostics | Assign, verify, intentional-difference review (except mandatory security violations) | Platform + explicit tenant | `/system-admin/security/distributed-enforcement` |
| `SECURITY_ADMIN` | Full governed mutations + emergency restriction | Platform & tenant diagnostics | Full remediation governance | Platform + explicit tenant | `/security-admin/enforcement` |
| `AUDIT_ADMIN` | Read-only (blocked from mutations) | Platform & tenant audit/parity | Read-only + audit history | Platform | `/audit-admin/enforcement` |
| `COMPLIANCE_ADMIN` | Read-only (blocked from mutations) | Platform & readiness | Read-only | Platform | `/compliance-admin/enforcement` |
| `COMPANY_OWNER` / `COMPANY_ADMIN` | Read-only mode/parity status for own company | Strictly scoped to verified `tenantId` via `TenantAuthorizationService` | Own-tenant discrepancies only | Verified `CompanyMember` tenant only | Company workspace API / scoped view |
| `USER` / `CANDIDATE` / `INTERVIEWER` | Denied (`403 Forbidden`) | Denied (`403 Forbidden`) | Denied (`403 Forbidden`) | N/A | Blocked |

## Independent Readiness & Phase 08 Verification

- **Module 40 Implementation Readiness:** `GO` (PDP/PEP/PIP/PAP, 26 adapters, obligations, distribution, modes, parity, discrepancies, internal/async/WS/search/export enforcers, DB schema `V1_14`, APIs, and React console implemented and verified via 48/48 Maven backend tests + `tsc -b`/Vite production build + 10/10 Node UI tests).
- **Module 40 Production Feature Activation Readiness:** `NO_GO` (blocked by pre-existing `NO_GO` in `RoleRegistryService`, `PermissionRegistryService`, `PermissionConstraintService`, `GrantAuthorityService`, and unexecuted live Redis / Testcontainers PostgreSQL runtime in this workspace).
- **Phase 08 Implementation Readiness (Modules 36–40):** `GO`
- **Phase 08 Security Gate:** `NO_GO` for unrestricted production activation until prerequisite registries (`M11/M12/M18/M24`) graduate from `NO_GO` and live PostgreSQL + Redis CI verification passes.
- **Application-Wide Migration Readiness:** `NO_GO` (reserved for Modules 56–70; legacy paths preserved).
- **Module 41 Dependency Readiness:** `CONDITIONAL_GO` — contracts for identity, roles, permissions, tenants, requests, decisions, mandatory obligations, policy governance, simulation, distributed enforcement, adapters, security revisions, audit, and outbox events are implemented and ready for Module 41 (Access Request Management & Multi-Stage Approval Workflows) consumption.

## Observed Verification Metrics & Environment Boundaries

| Check | Scope | Result | Environment / Notes |
|---|---|---|---|
| Targeted Maven Test Suite (`.\mvnw.cmd test`) | 12 classes: `CanonicalPolicyEvaluationAndPdpTest` (4), `DistributedAsyncWebSocketSearchExportSecurityTest` (5), `Module40EnforcementIntegrationTest` (5), `PepAdapterModeAndObligationSecurityTest` (5), `ShadowParityAndDiscrepancyGovernanceTest` (3), `PolicyGovernanceServiceTest` (3), `PolicyDefinitionValidatorTest` (3), `PolicyEvaluationEngineTest` (2), `PolicySimulationServiceTest` (2), `TenantAuthorityRemediationTest` (9), `SupportChatWebSocketAuthorizationTest` (3), `WebSocketAuthInterceptorTest` (4) | **48/48 passed** (0 failures, 0 errors, 0 skipped; `02:59 min`) | `test` profile uses H2 `MODE=PostgreSQL` (`ddl-auto: create-drop`, `spring.flyway.enabled: false`, `app.redis.enabled: false`). |
| Frontend Build (`npm --prefix frontend run build`) | `tsc -b && vite build && node scripts/sync-build.mjs` | **Passed** (`2621 modules`, `10.03s`) | Synced into `src/main/resources/static/` / `target/classes/static`. |
| Frontend Security & Architecture Tests (`node --test`) | `admin-roles-react-experience.test.mjs` (7) + `module40-distributed-enforcement.test.mjs` (3) | **10/10 passed** (`242.16ms`) | Verified route integration, tenant/correlation headers, complexity limits, non-authoritative shadow labels. |
| Live PostgreSQL / Testcontainers / Live Redis / Secret Scanner (`python`) | `V1_13`/`V1_14` Flyway live execution, live Redis cluster failure drills, `scripts/audit/scan_secrets.py` | **Not executed locally** | `docker`, `psql`, `redis-server`, and `python` are absent from local PATH (port `6379` closed; local port `5432` untouched per DB rules). Must run in CI with Docker + PostgreSQL + Redis. |
