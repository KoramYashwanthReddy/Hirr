# HIAM Module 47 — Enterprise Access Certification & Recertification

## Scope & Architecture

Module 47 implements centralized enterprise access certification across PostgreSQL (`V1_30__iam_access_certification_module_47.sql`), backend domain & REST APIs (`com.hyrrapp.common.iam.certification`), lock-coordinated overdue scheduling (`AccessCertificationScheduler`), and role-specific React 19 / TypeScript / Tailwind CSS v4 workspaces.

## Enforced Security & Certification Controls

- **Immutable Snapshots & Drift Detection:** Captures SHA-256 `snapshot_digest` over active roles, direct permissions, and privileged sessions at campaign launch; detects post-snapshot mutations as `DRIFT_DETECTED` and blocks retention.
- **No Self-Certification & No Auto-Retention:** DB `CHECK` constraint `reviewer_id <> principal_id` and service checks forbid self-certification; `completeCampaign` rejects completion while any `UNREVIEWED` item exists; overdue policies (`ESCALATE`, `REVOKE_FAIL_CLOSED`, `BLOCK_RETENTION`) never auto-retain unreviewed access.
- **SoD & Protected Permissions:** Retention is blocked if the target holds conflicting roles under active `iam_sod_rules` or if the item is a protected permission.
- **Separate Remediation & Verification:** Campaign completion distinguishes `COMPLETED_PENDING_REMEDIATION` from `COMPLETED`, and remediation revokes underlying `RoleAssignmentEntity`, `PermissionGrantEntity`, and `PrivilegedSessionEntity` records with audit & outbox events.

## Readiness Decisions

- **Module 47 Implementation Readiness:** `GO`
- **Authorization Activation & Production Readiness:** `NO_GO` (preserves `IAM-R1`..`IAM-R6` `NO-GO` gates, delegation disabled, `REDIS_ENABLED=false`, and CI PostgreSQL verification pending)
