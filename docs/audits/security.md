# Security audit notes

## Verified configuration

- `src/main/java/com/hyrrapp/config/SecurityConfig.java` enables `@EnableMethodSecurity` and configures stateless sessions.
- Authentication chain includes JWT, API key, rate-limit, correlation, tenant-context, internal-service, platform-maintenance, logging and gateway sanitation filters.
- Most unmatched requests require authentication; method-level `@PreAuthorize` is present across modules.
- Password encoder bean uses BCrypt. JWT secret is property-backed (`JWT_SECRET`); secret values were not read.
- CORS and CSP are configured in the same security configuration.

## Risks requiring follow-up

| ID | Severity | Evidence | Risk / next verification |
|---|---|---|---|
| RISK-0001 | P1_HIGH | `application.yaml`: `ddl-auto` default is `update` | Confirm production profile overrides to a migration-managed, non-mutating mode. |
| RISK-0002 | P2_MEDIUM | `SecurityConfig.java`: CSRF disabled; stateless configuration | Confirm browser credentials are not ambient cookies and test CSRF assumptions. |
| RISK-0003 | P2_MEDIUM | CSP permits `unsafe-inline`, `unsafe-eval`, broad `https:` | Review required sources and remove broad directives where possible. |
| RISK-0004 | P1_HIGH | Annotation role strings differ from canonical `Role` enum | Test granted authorities and access-denied behavior per route. |
| RISK-0005 | P1_HIGH | Large controller surface and custom authorization beans | Run route-level authorization matrix including cross-tenant/resource-ID attacks. |

These are audit risks, not confirmed exploitable vulnerabilities. No dynamic security tests were run.

## Module 42 delegation containment (2026-12-02)

Static inspection found a persisted delegation workflow under
`common.iam.delegation` with draft, submission, independent approval, recipient
acceptance, suspension, cancellation, revocation, relinquishment, ancestry, and
outbox evidence. It is a workflow record only; it is not a permission source.

The V1.0.0 authorization policy now explicitly denies the activation command
regardless of registry or grant-boundary readiness. The evaluator also reports
`DELEGATION_ACTIVATION_DISABLED_BY_POLICY_V1_0_0`, preventing a readiness change
from being interpreted as activation approval. No Redis path, production
governance enrollment, or alternate effective-permission authority was added.

Remaining recovery dependencies: canonical role and permission authority,
persisted grant-boundary authority, a verified effective-permission pipeline,
resource ownership contracts, and end-to-end PostgreSQL/browser verification.
These dependencies must be independently approved before activation can be
considered, rather than being bypassed by this workflow.

## Module 43 temporal access governance (2026-12-02)

Module 43 (`com.hyrrapp.common.iam.temporal`, `V1_26__iam_temporal_access_module_43.sql`)
implements time-bound role/permission requests, approved policy duration limits
(Standard 7d, Sensitive 24h, JIT/Protected 4h, Break-glass 60m), UTC interval
enforcement (`effectiveFrom <= now < expiresAt`), decision-time expiration
independent of scheduler availability, independent approval, fresh approval for
renewals/extensions, early revocation with immediate assignment invalidation,
append-only history, transactional outbox events, lock-coordinated lifecycle
scheduling, and role-specific React 19 UI workspaces.

Fail-closed NO-GO controls remain intact: `TemporalAccessService.approve`
transitions requests to `ACTIVATION_BLOCKED` whenever canonical role/permission
registries, permission constraints, active `GovernanceEnrollmentEntity`, or
`GrantAuthorityService` are unverified. Delegation remains disabled
(`DELEGATION_ACTIVATION_DISABLED_BY_POLICY_V1_0_0`) and `REDIS_ENABLED=false`.

## Module 44 privileged access & break-glass governance (2026-12-02)

Module 44 (`com.hyrrapp.common.iam.pam`, `V1_27__iam_privileged_access_module_44.sql`)
implements privileged eligibility separation (eligibility grants zero active
permissions), quorum approval (minimum 2 independent approvers with mandatory
security governance participation), canonical-person separation across requester,
target, approvers, issuer, and reviewer, bound step-up authentication
(`PAM_SESSION:<id>:<intentDigest>`), JIT elevation (max 4 hours), emergency
break-glass access (max 60 minutes with mandatory incident reference and
independent post-emergency review), immediate revocation with refresh-token
invalidation, append-only activity history, and role-specific React 19 UI
workspaces. Fail-closed `ACTIVATION_BLOCKED` preserves all `NO-GO` gates.

## Module 45 SoD, dual-control & Phase 09 readiness (2026-12-02)

Module 45 (`com.hyrrapp.common.iam.sod`, `V1_28__iam_sod_and_dual_control_module_45.sql`)
implements centralized Separation of Duties (`STATIC_ROLE`, `STATIC_PERMISSION`,
`DYNAMIC_SESSION`, `HISTORICAL_TRANSACTION`), sensitive action classification
(unclassified actions blocked fail-closed), maker-checker dual-control workflows
with SHA-256 `intent_digest` binding, canonical-person uniqueness across
accounts (`uk_dc_app_req_person`), mandatory security governance participation
for sensitive/privileged actions, conflict investigation/remediation, and
append-only `iam_sod_governance_history`.

Phase 09 integrated readiness (Modules 41–45): Implementation Readiness is `GO`;
Production Activation Readiness remains `NO_GO` until IAM-R1..IAM-R6
dependencies (canonical role/permission registries, permission constraints,
persisted grant boundaries, active governance enrollments, effective-permission
enforcement, and CI PostgreSQL container verification) are resolved. Delegation
remains disabled (`Policy V1.0.0`) and `REDIS_ENABLED=false`.

## Module 46 JML access lifecycle governance (2026-12-02)

Module 46 (`com.hyrrapp.common.iam.jml`, `V1_29__iam_jml_lifecycle_module_46.sql`)
implements Joiner, Mover, Leaver, and Rehire lifecycle management with
ordered provisioning tasks, obsolete access revocation prior to replacement
provisioning, protected-permission and SoD blocking, out-of-order sequence
rejection, idempotency, leaver deprovisioning (roles, permissions, temporal
access, PAM sessions, refresh-token invalidation), independent completion
verification, and append-only `iam_jml_execution_history`. Fail-closed
`PROVISIONING_BLOCKED` preserves all `NO-GO` gates.

## Module 47 access certification governance (2026-12-02)

Module 47 (`com.hyrrapp.common.iam.certification`, `V1_30__iam_access_certification_module_47.sql`)
implements periodic and scoped access certification campaigns with immutable
SHA-256 access snapshots, self-certification prohibition (`reviewer_id <> principal_id`),
post-snapshot drift detection (`DRIFT_DETECTED`), SoD and protected-permission
retention blocks, fail-closed overdue policies (never auto-retaining unreviewed
access), separate review-decision and remediation tracking (`COMPLETED_PENDING_REMEDIATION`
vs `COMPLETED`), and append-only `iam_certification_history`. All `NO-GO` gates,
delegation disabled (`Policy V1.0.0`), and `REDIS_ENABLED=false` remain intact.

## Module 48 access-risk detection and remediation (2026-12-02)

Module 48 (`com.hyrrapp.common.iam.risk`, `V1_31__iam_access_risk_detection_module_48.sql`)
implements centralized access-risk detection and remediation with explicit policy configuration
(`auto_remediation_enabled = FALSE`), lock-coordinated periodic and idempotent on-demand scans,
open-finding SHA-256 deduplication (`uk_risk_finding_open_fingerprint`), honest telemetry
classification (`SUFFICIENT` vs `INSUFFICIENT_TELEMETRY`), service/emergency identity exclusion
from interactive inactivity checks, canonical-person separation, maker-checker remediation
approval/execution, and append-only `iam_access_risk_history` (`42501`). Read-only
`AUDIT_ADMIN` and `COMPLIANCE_ADMIN` roles are blocked on all mutating endpoints and rendered
in `readOnly` mode in `SystemAdminAccessRiskPage`. All `NO-GO` gates, delegation disabled
(`Policy V1.0.0`), and `REDIS_ENABLED=false` remain intact.

## Module 49 enterprise compliance governance (2026-12-02)

Module 49 (`com.hyrrapp.common.iam.compliance`, `V1_32__iam_compliance_governance_module_49.sql`)
implements centralized IAM compliance governance with versioned policies (`iam_compliance_policies`),
framework/control mappings (`iam_compliance_controls` for `ISO_27001`, `SOC_2`, `GDPR`, `DPDP_ACT`,
and `CUSTOM`), automated and manual evidence (`iam_compliance_evidence` with SHA-256 tamper detection,
`chk_compliance_evidence_no_self_validation`, legal-hold/retention delete protection `42501`),
independent control effectiveness assessments (`iam_compliance_assessments`), and append-only
`iam_compliance_audit_history` (`42501`). Unresolved `IAM-R1`..`IAM-R6` gates are recorded as
unverified rather than compliant, `AUDIT_ADMIN` is strictly read-only, and all `NO-GO` gates,
delegation disabled (`Policy V1.0.0`), and `REDIS_ENABLED=false` remain intact.

## Module 50 access remediation, exceptions, risk acceptance & Phase 10 gate (2026-12-02)

Module 50 (`com.hyrrapp.common.iam.remediation`, `V1_33__iam_remediation_exceptions_module_50.sql`)
implements centralized remediation case management (`iam_remediation_cases`), time-bound
governance exceptions (`iam_governance_exceptions`), formal risk acceptances (`iam_risk_acceptances`),
and append-only `iam_remediation_history` (`42501`). Enforces canonical-person separation,
maker-checker execution, independent remediation verification, protected-permission exception
prohibition, fresh approval on renewals, and lock-coordinated expiration/escalation. Read-only
`AUDIT_ADMIN` and `COMPLIANCE_ADMIN` roles are blocked on all mutating endpoints.

**Phase 10 Integrated Readiness Gate (Modules 46–50):**
- **Implementation Readiness:** `READY` across Modules 46 (JML), 47 (Certification), 48 (Access Risk),
  49 (Compliance Governance), and 50 (Remediation, Exceptions & Risk Acceptance).
- **Production Activation Readiness:** `NO-GO` (pending CI PostgreSQL execution of `V1_29`–`V1_33`
  integration tests and closure of `IAM-R1`..`IAM-R6` canonical registry activation gates).
  Delegation (`Policy V1.0.0`) and `REDIS_ENABLED=false` remain disabled.

## Module 51 enterprise IAM administration console & governed role workspace (2026-12-03)

Module 51 (`com.hyrrapp.common.iam.admin`, `V1_34__iam_admin_dashboard_and_role_governance_module_51.sql`)
implements the centralized IAM Command Center dashboard (Executive, Governance, Operational overviews
with explicit `AVAILABLE` / `UNAVAILABLE` / `UNVERIFIED` indicators and `IAM-R1`..`IAM-R6` gate tracking)
and the governed System Role Management workspace (`iam_admin_role_change_requests` with separate
`requested`, `approved`, `published`, and `effective` states, `chk_iam_m51_no_self_approve`,
`chk_iam_m51_no_self_execute`, and append-only `iam_admin_activity_history` `42501`).
Protected/reserved system role mutations are rejected, account state is revalidated against `users`
before mutations, `AUDIT_ADMIN` and `COMPLIANCE_ADMIN` are strictly read-only, `RoleRegistryAuthorityService`
and `RoleRegistryMutationAuthority` `NO-GO` controls remain fail-closed, delegation (`Policy V1.0.0`)
remains disabled, and `REDIS_ENABLED=false`.

## Module 52 permission catalog, role hierarchy explorer & matrix (2026-12-03)

Module 52 (`com.hyrrapp.common.iam.matrix`, `V1_35__iam_permission_catalog_hierarchy_matrix_module_52.sql`)
implements the centralized Permission Catalog (`IamPermissionCatalogService`), bounded Interactive Role
Hierarchy Explorer with circular dependency rejection (`IamRoleHierarchyExplorerService`), and Enterprise
Role-Permission Matrix with `EXPLICIT_DENY` precedence, protected-permission rejection, role-to-role
comparison, governed bulk change requests (`chk_iam_m52_no_self_approve`, `chk_iam_m52_no_self_execute`),
append-only `iam_m52_audit_history` (`42501`), and authorized CSV export. `AUDIT_ADMIN` and
`COMPLIANCE_ADMIN` are strictly read-only, publishing/effective enforcement remains fail-closed under
Modules 16–17 `NO-GO` and `IAM-R1`..`IAM-R6`, delegation (`Policy V1.0.0`) remains disabled, and
`REDIS_ENABLED=false`.

## Module 53 identity access explorer, effective permissions & access governance (2026-12-03)

Module 53 (`com.hyrrapp.common.iam.explorer`, `V1_36__iam_identity_explorer_effective_access_module_53.sql`)
implements the centralized Identity Access Explorer (`IamIdentityExplorerService`) with field-level email
masking and cross-tenant membership checks, Effective Permissions Analysis (`IamEffectiveAccessService`)
reusing `EffectivePermissionService` (never promoting `PARTIAL` or `INDETERMINATE` to `ALLOW`, preserving
explicit `DENY` precedence), and Governed Access Assignment Workspace (`IamAccessAssignmentGovernanceService`)
enforcing no-self-assignment, protected target rejection, `chk_iam_m53_no_self_approve`,
`chk_iam_m53_no_self_execute`, and append-only `iam_m53_audit_history` (`42501`). `AUDIT_ADMIN` and
`COMPLIANCE_ADMIN` are strictly read-only, provisioning remains fail-closed (`PROVISIONING_BLOCKED`) under
`IAM-R1`..`IAM-R6` `NO-GO`, delegation (`Policy V1.0.0`) remains disabled, and `REDIS_ENABLED=false`.

## Module 54 company access, custom roles & organization governance (2026-12-03)

Module 54 (`com.hyrrapp.common.iam.company`, `V1_37__iam_company_access_governance_module_54.sql`)
implements strict tenant-isolated Company Access Administration (`IamCompanyAccessService`), Company
Custom Role Governance (`IamCompanyCustomRoleService`) enforcing company permission ceilings and
rejecting protected platform permissions/reserved role codes, and Organization Governance
(`IamCompanyOrgGovernanceService`) preventing circular hierarchies, cross-company parents, and implicit
cross-unit permission inheritance. Ownership transfer requests require `COMPANY_OWNER`, self-approval
and self-execution are blocked (`chk_iam_m54_no_self_approve`, `chk_iam_m54_no_self_execute`),
`iam_m54_audit_history` is append-only (`42501`), `AUDIT_ADMIN` and `COMPLIANCE_ADMIN` are strictly
read-only, authority execution remains fail-closed under `IAM-R1`..`IAM-R6` `NO-GO`, delegation
(`Policy V1.0.0`) remains disabled, and `REDIS_ENABLED=false`.

## Module 55 enterprise governance hub & Phase 11 integrated readiness gate (2026-12-03)

- Added Module 55 migration (`V1_38__iam_enterprise_governance_hub_module_55.sql`) with
  `iam_m55_policy_change_requests` (`chk_iam_m55_no_self_approve`, `chk_iam_m55_no_self_execute`)
  and append-only `iam_m55_audit_history` (`42501` trigger).
- Added `com.hyrrapp.common.iam.governance` (`IamPolicyGovernanceService`,
  `IamGovernanceHubService`, `IamGovernanceController`) unifying policy governance, isolated
  simulation, and cross-module approval inbox (`M51_ROLE`, `M52_MATRIX`, `M53_ASSIGNMENT`,
  `M55_POLICY`) while preserving `AUDIT_ADMIN`/`COMPLIANCE_ADMIN` read-only enforcement and
  fail-closed `EXECUTION_BLOCKED` on live policy publication under `IAM-R1`..`IAM-R6` `NO-GO`.
- **Phase 11 Integrated Readiness Gate (Modules 51–55):** Implementation is `READY` (backend
  30 targeted tests run: 29 passed, 1 skipped `IamGovernancePostgresIntegrationTest` due to no
  local Docker; frontend production build and 11/11 Module 51–55 UI tests passed). Production
  activation remains `NO-GO` until `IAM-R1`..`IAM-R6` close and PostgreSQL integration tests
  execute in CI. Delegation (`Policy V1.0.0`) remains disabled and `REDIS_ENABLED=false`.

