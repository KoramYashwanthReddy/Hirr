# Module 22 — Multiple role assignments and scoped grants

## Implementation boundary

Module 22 adds a canonical assignment boundary under `common.contract.accessassignment`. It does not replace existing company membership, support assignment, interview assignment, API-key scope, billing delegation, or resource assignment workflows. Those systems remain owners of their existing records until an explicitly approved migration.

The storage model separates administrative role assignments and direct permission grants. Both creation APIs now reject activation while their canonical registry's production activation gate is false. This is containment, not completion of grant-boundary governance. Role definitions and permission definitions still come from read-only compatibility registries.

## Scope and security semantics

The repository currently exposes verified platform and company boundaries for this contract. Platform assignments require a `CORE_SYSTEM:*` role and no tenant. Company assignments require a `COMPANY:*` role and a verified tenant. Workspace, organization, resource, service, and environment scopes are rejected until their canonical ownership contracts are verified.

Only platform administrators or verified company owners/admins may mutate assignments. Client-created records must use the administrative source; trusted membership, invitation, machine, and provisioning sources cannot be impersonated through this API. Self-assignment, inactive targets, unknown roles, cross-scope role combinations, duplicate active assignments, and stale revocation versions fail closed.

Direct permissions require a canonical permission that is registered, grantable, assignable, and valid for the requested scope. The current permission registry reports discovered/unverified and non-grantable definitions, so direct grants intentionally remain blocked until the registry lifecycle is activated by the owning module.

## Persistence and APIs

- `iam_role_assignments`: versioned role assignments with source, scope, status, and justification.
- `iam_direct_permission_grants`: versioned allow/deny contribution records.
- `iam_access_assignment_audit`: append-oriented mutation evidence.
- Migration: `src/main/resources/db/migration/V1_9__iam_access_assignments_module_22.sql`.
- Forward integrity migration: `V1_10__iam_assignment_integrity.sql` adds live-assignment uniqueness with PostgreSQL `NULLS NOT DISTINCT`, principal/tenant foreign keys, source/version checks, and an audit mutation rejection trigger. Existing duplicates or orphans cause migration failure; they are not silently deleted. Apply during a controlled maintenance window because index creation and constraint validation take locks. Prefer a forward fix over removal of audit history.

Revocation now requires a nonnegative `expectedVersion`. Tenant inspection requires company owner/admin authorization. Disabled, locked or expired actors cannot administer or inspect assignments. Outbox propagation, session invalidation, time-limited lifecycle and protected-role continuity remain unfinished.

Endpoints:

- `POST /api/v1/access-assignments/roles`
- `POST /api/v1/access-assignments/permissions`
- `GET /api/v1/access-assignments/principals/{principalId}?tenantId={id}`
- `POST /api/v1/access-assignments/roles/{assignmentId}/revoke`
- `POST /api/v1/access-assignments/permissions/{grantId}/revoke`

These records are contribution inputs for the future effective permission engine. They do not by themselves alter existing JWT authorities or authorize resource access.

## Verification boundary

Static source and unit-test artifacts are present. PostgreSQL migration execution, Redis invalidation, distributed event propagation, frontend workspaces, and end-to-end authorization remain unverified until the required dependencies and services are available.
