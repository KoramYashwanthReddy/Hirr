# HIAM Module 43 — Temporary Access Management & Time-Bound Assignments

## Scope & Architecture

Module 43 implements enterprise temporary access management across PostgreSQL (`V1_26__iam_temporal_access_module_43.sql`), backend domain & REST APIs (`com.hyrrapp.common.iam.temporal`), Module 22/41/42 integrations, lock-coordinated lifecycle scheduling, and role-specific React 19 / TypeScript / Tailwind CSS v4 workspaces.

## Enforced Policy & Security Controls

- **Approved Duration Caps (`TemporalAccessPolicy` + DB `CHECK` constraints):**
  - `STANDARD`: max 7 days (`PT168H`)
  - `SENSITIVE`: max 24 hours (`PT24H`)
  - `JIT_PROTECTED`: max 4 hours (`PT4H`, explicit authorization required)
  - `BREAK_GLASS`: max 60 minutes (`PT1H`, explicit authorization required)
- **Authoritative UTC Window:** `effectiveFrom <= now < expiresAt`, enforced at decision time (`evaluateAtDecisionTime`) independent of scheduler availability.
- **Fail-Closed Authority Gates:** Integrates `RoleRegistryService`, `PermissionRegistryService`, `PermissionConstraintService`, `GovernanceEnrollmentRepository`, `GrantAuthorityService`, and `DelegationAuthorityEvaluator` (delegation remains disabled by Policy V1.0.0; `REDIS_ENABLED=false`). When canonical authorities are unverified, approval transitions to `ACTIVATION_BLOCKED` rather than bypassing `NO-GO` controls.
- **Lifecycle & Concurrency:** Optimistic `@Version`, `PESSIMISTIC_WRITE` bounded batches, `ProcessingScheduledLockEntity` lease lock with missed-execution restart recovery, `idempotency_key` deduplication, append-only `iam_temporal_access_history` trigger, and `ProcessingOutboxEventEntity` invalidation events.

## Role-Specific UI Routes

- `/system-admin/security/temporal-access` (`SYSTEM_ADMIN`)
- `/security-admin/temporal-access` (`SECURITY_ADMIN`)
- `/audit-admin/temporal-access` (`AUDIT_ADMIN`, read-only oversight)
- `/compliance-admin/temporal-access` (`COMPLIANCE_ADMIN`, read-only oversight)

## Readiness Decisions

- **Implementation Readiness:** `GO` (all backend, migration, API, and React UI components implemented and verified in unit/MockMvc/Node/Vite checks).
- **Authorization Activation Readiness:** `NO_GO` (preserves pre-existing `IAM-R1`..`IAM-R6` `NO_GO` gates on canonical role/permission registries, persisted grant boundaries, and governance enrollment).
- **Production Readiness:** `NO_GO` (blocked by upstream `NO-GO` authorization gates and local Docker Desktop daemon unavailability for `TemporalAccessPostgresIntegrationTest`).
