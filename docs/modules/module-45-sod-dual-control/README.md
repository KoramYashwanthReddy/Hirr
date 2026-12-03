# HIAM Module 45 — Separation of Duties, Dual Control & Phase 09 Readiness

## Scope & Architecture

Module 45 implements centralized Separation of Duties (SoD), conflict detection/remediation, maker-checker dual-control governance, and Phase 09 integrated readiness across PostgreSQL (`V1_28__iam_sod_and_dual_control_module_45.sql`), backend domain & REST APIs (`com.hyrrapp.common.iam.sod`), and role-specific React 19 / TypeScript / Tailwind CSS v4 workspaces.

## Enforced Controls

- **Sensitive Action Classification (`iam_sensitive_action_classifications`):** Standard actions require `>= 1` independent approver; Sensitive & Privileged actions (`ROLE_CHANGE`, `PERMISSION_CHANGE`, `POLICY_PUBLISH`, `PRIVILEGED_ELEVATION`, `GOVERNANCE_ENROLLMENT`, `OWNERSHIP_TRANSFER`) require `>= 2` independent approvers with mandatory security governance participation. Unclassified actions are blocked fail-closed.
- **Canonical-Person Separation:** Enforced across maker, target, approvers, and issuer (`uk_dc_app_req_user` + `uk_dc_app_req_person` prevent multiple accounts of the same canonical person from satisfying quorum).
- **Static, Dynamic & Historical SoD Detection:** Evaluates active `iam_sod_rules` against `RoleAssignmentEntity`, `PermissionGrantEntity`, active `TemporalAccessRequestEntity`, active `PrivilegedSessionEntity`, and historical `EXECUTED` `DualControlRequestEntity` records.
- **Atomic Execution & Fail-Closed Gates:** Approval alone (`APPROVED_READY`) never executes an action. Execution revalidates `intent_digest`, expiration, quorum, conflicts, and canonical authorities (`RoleRegistryService`, `PermissionRegistryService`, `PermissionConstraintService`, `GovernanceEnrollmentRepository`, `GrantAuthorityService`, `DelegationAuthorityEvaluator`). Unverified canonical authority transitions to `EXECUTION_BLOCKED`.

## Phase 09 Integrated Readiness (Modules 41–45)

- **Module 41 (Access Requests):** Implementation `GO` / Activation `NO_GO`
- **Module 42 (Delegation Governance):** Implementation `GO` / Activation `NO_GO` (explicitly disabled by Policy V1.0.0)
- **Module 43 (Temporary Access):** Implementation `GO` / Activation `NO_GO`
- **Module 44 (Privileged Access / PAM / JIT):** Implementation `GO` / Activation `NO_GO`
- **Module 45 (SoD & Dual Control):** Implementation `GO` / Activation `NO_GO`
- **Phase 09 Integrated Decision:** Implementation `GO`, Production Activation `NO_GO` (delegation disabled, `REDIS_ENABLED=false`, IAM-R1..IAM-R6 preserved).
