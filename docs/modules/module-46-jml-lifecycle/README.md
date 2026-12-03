# HIAM Module 46 — Joiner-Mover-Leaver (JML) Access Lifecycle Management

## Scope & Architecture

Module 46 implements centralized Joiner, Mover, Leaver, and Rehire access lifecycle management across PostgreSQL (`V1_29__iam_jml_lifecycle_module_46.sql`), backend domain & REST APIs (`com.hyrrapp.common.iam.jml`), lock-coordinated scheduling (`JmlLifecycleScheduler`), and role-specific React 19 / TypeScript / Tailwind CSS v4 workspaces.

## Enforced Security & Lifecycle Controls

- **Default-Deny & Protected Permissions:** Protected/non-assignable permissions are rejected; `REHIRE` requires fresh explicit approval and never restores prior revoked access automatically.
- **Mover Privilege-Accumulation Prevention:** `REVOKE_OBSOLETE_ACCESS` tasks execute before `PROVISION_ACCESS` tasks; SoD conflicts (`SodRuleRepository`) are checked at creation and execution.
- **Leaver Deprovisioning:** Revokes active `RoleAssignmentEntity`, `PermissionGrantEntity`, `TemporalAccessRequestEntity` (Module 43), and `PrivilegedSessionEntity` (Module 44), invalidates refresh tokens via `RefreshTokenService.revokeAllUserTokens`, and emits `IAM_JML_LEAVER_DEPROVISIONED`.
- **Fail-Closed Provisioning:** Unverified canonical registries, `PermissionConstraintService`, `GovernanceEnrollmentRepository`, or `GrantAuthorityService` transition provisioning tasks to `BLOCKED` and cases to `PROVISIONING_BLOCKED`.
- **Idempotency & Ordering:** `idempotency_key` partial unique index and monotonic `event_sequence` check prevent duplicate or out-of-order lifecycle execution.

## Readiness Decisions

- **Module 46 Implementation Readiness:** `GO`
- **Authorization Activation & Production Readiness:** `NO_GO` (preserves `IAM-R1`..`IAM-R6` `NO-GO` gates, delegation disabled, `REDIS_ENABLED=false`, and CI PostgreSQL verification pending)
