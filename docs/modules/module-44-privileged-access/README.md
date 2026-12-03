# HIAM Module 44 — Privileged Access Management, JIT Elevation & Break-Glass

## Scope & Architecture

Module 44 implements enterprise Privileged Access Management (PAM) across PostgreSQL (`V1_27__iam_privileged_access_module_44.sql`), backend domain & REST APIs (`com.hyrrapp.common.iam.pam`), step-up authentication (`StepUpAuthorizationEntity`), session/token invalidation (`RefreshTokenService`), lock-coordinated expiration (`PrivilegedSessionScheduler`), and role-specific React 19 / TypeScript / Tailwind CSS v4 workspaces.

## Enforced Security & Authorization Controls

- **No Standing Privileges:** `iam_privileged_eligibilities` records eligibility only and never grants active permissions.
- **Duration & Incident Limits (`PrivilegedAccessPolicy` + DB `CHECK` constraints):**
  - `JIT_ELEVATION`: maximum 4 hours (240 minutes).
  - `BREAK_GLASS`: maximum 60 minutes + mandatory `incident_reference` + mandatory independent post-emergency review (`PENDING_REVIEW` -> `REVIEWED_APPROVED` / `REVIEWED_FLAGGED`).
- **Quorum & Canonical-Person Separation:** Minimum 2 independent approvers with mandatory security governance participation; requester, target, approvers, issuer, and emergency reviewer must be distinct canonical persons.
- **Bound Step-Up Authentication:** Activation requires a fresh, unconsumed `StepUpAuthorizationEntity` bound to `PAM_SESSION:<sessionId>:<intentDigest>`.
- **Fail-Closed Authority Gates:** Integrates `RoleRegistryService`, `PermissionRegistryService`, `PermissionConstraintService`, `GovernanceEnrollmentRepository`, `GrantAuthorityService`, and `DelegationAuthorityEvaluator` (delegation disabled; `REDIS_ENABLED=false`). Unverified canonical authority transitions sessions to `ACTIVATION_BLOCKED`.
- **Decision-Time Expiration & Immediate Revocation:** `evaluateAtDecisionTime` enforces `effectiveFrom <= now < expiresAt` independent of scheduler availability; `revokeSession` immediately revokes the session, bumps `securityRevision`, revokes user refresh tokens, and emits `IAM_PRIVILEGED_SESSION_INVALIDATED` outbox events.

## Role-Specific UI Routes

- `/system-admin/security/privileged-access` (`SYSTEM_ADMIN`)
- `/security-admin/privileged-access` (`SECURITY_ADMIN`)
- `/audit-admin/privileged-access` (`AUDIT_ADMIN`, read-only oversight)
- `/compliance-admin/privileged-access` (`COMPLIANCE_ADMIN`, read-only oversight)

## Readiness Decisions

- **Implementation Readiness:** `GO`
- **Authorization Activation Readiness:** `NO_GO` (preserves pre-existing `IAM-R1`..`IAM-R6` `NO_GO` gates)
- **Production Readiness:** `NO_GO` (blocked by upstream `NO-GO` authorization gates and local Docker Desktop daemon unavailability for `PrivilegedAccessPostgresIntegrationTest`)
