# Module 23 — Effective permission resolution and shadow authorization

## Implementation boundary

Module 23 adds a canonical resolution contract under `common.contract.effectivepermission`. It consumes the existing canonical permission registry, Module 21 hierarchy authority, Module 22 assignment authority, company membership, and existing company role-permission configuration. It does not replace Spring Security, existing resource ownership checks, subscription entitlements, or domain-specific authorization services.

## Fail-closed semantics

The engine separates diagnostic contribution resolution from authorization enforcement. Every supported evaluation mode returns production `DENY`, including when a registered permission has an allow contribution. Registration is insufficient evidence of lifecycle publication, grant authority, resource authorization or entitlement. Incomplete resolution cannot produce a candidate allow. Explicit denies take precedence. Clients must never use `candidateOutcome` to enforce access.

The request's legacy `existingDecision` field remains accepted for compatibility but is not trusted evidence: `discrepancyDetected` is null until a server-side legacy comparison exists. The version vector is explicitly `UNVERIFIED`, rather than fabricated revision numbers. Locked, expired or disabled actors are rejected before target lookup; future-effective direct grants do not contribute, and malformed direct grants make resolution partial.

The current permission registry reports discovered/unverified and non-grantable definitions. Therefore this engine can expose candidate contributions and shadow results, but it intentionally cannot activate them for production authorization.

## Endpoints

- `POST /api/v1/effective-permissions/resolve`
- `POST /api/v1/effective-permissions/evaluate`
- `POST /api/v1/effective-permissions/shadow-evaluate`

The authenticated actor is the trusted source of identity. Client-supplied role lists, permission lists, tenant memberships and scope identifiers are not trusted. Subject inspection is limited to the subject itself or a global administrator; company evaluation requires verified tenant membership.

## Resolution inputs

- Existing active company membership role.
- Existing platform principal role.
- Active Module 22 role assignments.
- Active Module 22 direct grants.
- Module 21 published company hierarchy contributions.
- Existing active company role-permission mappings.

Resource ownership, commercial entitlement, session revocation and domain-specific restrictions remain mandatory downstream obligations. The engine does not aggregate unrelated scopes or interpret unsupported resource scopes.

## Verification boundary

The source contract, controller and unit-test surface are repository artifacts. PostgreSQL, Redis/cache invalidation, distributed synchronization, frontend dashboard, and end-to-end enforcement remain unverified until the required runtime services and dependency resolution are available.
