# HUSP Module 52 — Security and Privacy During Recovery

## 1. Core Security & Privacy Principles

Disaster recovery operations operate under heightened operational stress and emergency conditions. Under no circumstances may disaster recovery bypass, disable, or weaken HUSP security and privacy boundaries:

1. **Strict Administrative Authorization**:
   All disaster recovery endpoints under `/api/v1/search/admin/recovery/**` are restricted to principals with `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or `ROLE_SUPER_ADMIN`. Unauthenticated requests yield `401 Unauthorized`; non-admin authenticated users yield `403 Forbidden`.
2. **Tenant Isolation Invariance**:
   During index reconstruction, documents are strictly partitioned and indexed by `tenantId`. A recovery operation in Tenant A can never index or expose records belonging to Tenant B.
3. **Anti-Resurrection Tombstone Guarantee**:
   Records deleted pursuant to GDPR/CCPA "Right to be Forgotten" or administrative erasure are recorded in `SearchTombstone`. During any recovery operation (whether snapshot restore or PostgreSQL backfill), active tombstones **strictly suppress** deleted entities from entering the recovered index.
4. **Redaction & Credential Hygiene**:
   Recovery logs, preflight reports, plan metadata, and audit records must never output plaintext passwords, API keys, database connection strings, JWT bearer tokens, candidate personal identifiable information (PII), or private recruitment notes.

---

## 2. Anti-Resurrection Enforcement Mechanics

When a candidate requests data deletion under Module 44, a `SearchTombstone` is persisted in PostgreSQL:
- `tombstoneId`: UUID
- `tenantId`: Tenant identifier
- `entityFamily`: `CANDIDATE`
- `entityId`: Candidate UUID
- `deletedAt`: Instant
- `reason`: "GDPR Right to be Forgotten"

During Module 52 index reconstruction:
```java
// Query tombstone registry before writing to search index
boolean isTombstoned = tombstoneRepository.existsByTenantIdAndEntityFamilyAndEntityId(
    tenantId, family, entityId
);

if (isTombstoned) {
    plan.recordSuppressedTombstone();
    log.info("DR Reconstruction: Tombstone matched. Suppressing entityId: {}", entityId);
    continue; // DO NOT INDEX
}
```

If an operator accidentally restores an outdated OpenSearch snapshot, the pre-cutover reconciliation step scans all active tombstones and deletes any resurrected documents before the alias cutover gate is unlocked.

---

## 3. RBAC & Operational Audit Governance

Every administrative recovery action is explicitly audited with:
- `actorId`: User ID of the initiating administrator (e.g., `superadmin@hyrrapp.com`).
- `timestamp`: UTC timestamp of the action.
- `action`: `PLAN_CREATED`, `PREFLIGHT_EXECUTED`, `RECONSTRUCTION_STARTED`, `CUTOVER_EXECUTED`, `ROLLBACK_EXECUTED`, `DEGRADED_MODE_TOGGLED`.
- `targetIndex` & `sourceIndex`: Physical index names involved.
- `planId`: Unique recovery plan identifier.

All endpoints validate the principal's authorities via Spring Security `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")`.

