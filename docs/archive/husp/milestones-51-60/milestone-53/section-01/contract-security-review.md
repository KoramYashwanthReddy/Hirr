# HUSP Module 53 — Contract Security Review

## 1. Security Invariants Across Contract Evolution

Contract evolution must never degrade, bypass, or weaken HUSP security boundaries. During schema and API evolution, the following invariants are strictly enforced:

---

## 2. Server-Side Tenant Boundary Invariance

### The Client Spoofing Threat
Clients may attempt to supply a `tenantId` in request bodies (e.g. `{"query": "Staff Engineer", "tenantId": 999}`) to inspect another company's candidates or confidential job requisitions.

### Enforcement Mechanism:
- `DefaultSearchAuthorizationService.resolveEffectiveTenantId()` inspects the authenticated `SearchPrincipal`.
- If a client supplies a `tenantId` that contradicts their authenticated `companyId`, the system raises an immediate `AccessDeniedException: Access denied: client-supplied tenantId cannot override authenticated server-side tenant context`.
- Verified in `SearchContractCompatibilityTest.testTenantInvarianceAcrossContractEvolution()`: Attacker attempts to override tenant to `999L`; request is blocked with `AccessDeniedException`.

---

## 3. Candidate Privacy & Anti-Resurrection Tombstones

When a candidate exercises their GDPR/CCPA "Right to be Forgotten", their entity record is deleted from PostgreSQL and an immutable tombstone is recorded in `SearchTombstone`.

### Contract Evolution Invariance:
- Upstream producers emitting newer event schema versions (e.g. version 2 with expanded salary fields) cannot resurrect a tombstoned entity.
- In `SearchIngestionWorker.processEvent()`, the tombstone check occurs before indexing any create or update action.
- Verified in `SearchContractCompatibilityTest.testTombstoneSuppressionAcrossContractEvolution()`: Event with `schemaVersion: 2` attempting to update tombstoned entity `5001L` is actively suppressed (`SUCCESS_SKIPPED_DUPLICATE`).

---

## 4. Administrative Contract Governance Access Control

Administrative endpoints under `/api/v1/search/admin/contracts/**` provide visibility into contract inventories and change evaluation.
- Restricted strictly to principals with `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_SUPER_ADMIN` via Spring Security `@PreAuthorize`.
- Unauthenticated requests yield 401 Unauthorized; standard non-admin users yield 403 Forbidden.
- Verified in `SearchContractCompatibilityTest.testAdminControllerAuthorization()`.

