# Module 21 — Role hierarchy authority

## Status

Implemented as a persistence-backed, fail-closed hierarchy contract. Existing enum roles and permission registries remain authoritative for their current behavior; this module does not activate implicit inheritance in existing endpoints.

## Semantics

`inheritingRole -> inheritedRole` means that the first role may receive an authorization contribution from the second role. `ROLE_COMPOSITION` is treated as authorization-bearing for graph validation and resolution. Reporting lines, aliases, cloning and membership assignment are not represented as edges.

Definitions are tenant-scoped or global, and only `PUBLISHED` definitions participate in resolution. Draft mutation and publication require the tenant owner/admin boundary or a global platform administrator. Tenant validation is delegated to the existing `TenantAuthorizationService`.

## Safety controls

- Canonical role names are checked against the existing `Role` and `CompanyRole` enums.
- Self-edges and direct/indirect cycles are rejected before persistence.
- Drafts are locked with a pessimistic database lock during mutation/publication.
- Traversal is deterministic, bounded to 32 levels, and does not silently truncate a published graph.
- Tenant definitions are loaded separately from global definitions; no cross-tenant definition is exposed.
- This module supplies hierarchy contributions only. It does not replace the future effective permission engine or role-assignment lifecycle.

## API

- `POST /api/v1/role-hierarchies`
- `POST /api/v1/role-hierarchies/{definitionId}/relationships`
- `POST /api/v1/role-hierarchies/{definitionId}/validate`
- `POST /api/v1/role-hierarchies/{definitionId}/publish`
- `GET /api/v1/role-hierarchies/resolution?tenantId={id}&role={role}`

All responses use `ApiResponse`. Authorization and tenant checks are server-side; no frontend control is treated as security.

## Verification boundary

The migration and Java contract are present in the repository. PostgreSQL migration execution, Redis integration, frontend integration, and end-to-end authorization behavior require the corresponding services and are not implied by static source inspection.
