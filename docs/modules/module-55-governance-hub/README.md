# HIAM Module 55 — Enterprise Governance Hub (Policy, Requests, Approvals, PAM, Certification)

## Objective
Centralized enterprise IAM governance workspace uniting policy lifecycle management, isolated policy simulation, personal access requests, unified cross-module approval inbox, privileged access management (PAM), temporal grants, access certification, and remediation tracking without duplicating authoritative governance stores.

## Database & Migration
- `src/main/resources/db/migration/V1_38__iam_enterprise_governance_hub_module_55.sql`
  - `iam_m55_policy_change_requests`: Governed policy create/update/publish/rollback workflow with `chk_iam_m55_no_self_approve`, `chk_iam_m55_no_self_execute`, and optimistic `version` locking.
  - `iam_m55_audit_history`: Append-only governance audit history protected by `trg_iam_m55_audit_immutable` (`42501` on `UPDATE`/`DELETE`).
- Reuses existing tables: `iam_policy_governance_versions`, `iam_access_requests`, `iam_privileged_sessions`, `iam_temporal_access_requests`, `iam_certification_campaigns`, `iam_remediation_cases`, `iam_governance_exceptions`, and Module 51–53 pending request tables.

## Backend (`com.hyrrapp.common.iam.governance`)
- `IamPolicyGovernanceService`: Policy registry queries, version comparison, isolated policy simulation (`isolatedFromLiveRuntime = true`), governed request submission, independent dual-control decision, and fail-closed `publishPolicyRequest` (`EXECUTION_BLOCKED` under `IAM-R1`..`IAM-R6` `NO-GO`).
- `IamGovernanceHubService`: Aggregates `GovernanceHubDashboard`, unified approval inbox across `M51_ROLE`, `M52_MATRIX`, `M53_ASSIGNMENT`, and `M55_POLICY`, and `bulkDecide` delegating per-item validation to each owning service.
- `IamGovernanceController` (`/api/v1/iam/governance`):
  - `GET /dashboard`, `GET /inbox`, `POST /inbox/bulk-decision`
  - `GET /policies`, `GET /policies/compare`, `POST /policies/simulate`
  - `GET /policies/requests`, `POST /policies/requests`, `POST /policies/requests/{requestId}/decision`, `POST /policies/requests/{requestId}/publish`
  - All mutating `@PostMapping` endpoints enforce `!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')`.

## Frontend (`frontend/src/`)
- API & Hook: `iam-governance.api.ts`, `iam-governance.types.ts`, `useGovernanceHub.ts`
- Sections & Pages: `PolicyGovernanceSection.tsx`, `ApprovalInboxSection.tsx`, `SystemAdminPolicyGovernancePage.tsx`, `SystemAdminApprovalInboxPage.tsx`
- Routes wired for `SYSTEM_ADMIN`, `SUPER_ADMIN`, `SECURITY_ADMIN`, `AUDIT_ADMIN`, and `COMPLIANCE_ADMIN` (`/system-admin/security/policy-governance`, `/system-admin/security/approval-inbox`, and role-prefixed equivalents).

## Verification
- Backend unit & controller tests: `IamGovernanceModule55ServiceTest` (3 passed), `IamGovernanceControllerTest` (2 passed).
- PostgreSQL migration test: `IamGovernancePostgresIntegrationTest` (skipped locally because Docker is not running; requires CI PostgreSQL execution).
- Frontend tests & build: `npm --prefix frontend run build` (`tsc -b`, `vite build`, `sync-build.mjs`) and `node --test frontend/tests/module55-iam-governance.test.mjs` (2/2 passed).

## Phase 11 Integrated Readiness Gate (Modules 51–55)
- **Implementation Readiness:** `READY`
- **Production Activation:** `NO-GO` (all live role/matrix/assignment/custom-role/policy execution paths remain fail-closed until `IAM-R1`..`IAM-R6` close, CI PostgreSQL tests run, delegation `Policy V1.0.0` stays disabled, and `REDIS_ENABLED=false`).
