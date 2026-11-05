# Module 51 — Concurrent Update and Deletion Handling (Scope D)

## 1. Challenge of Concurrent Mutations

While historical backfill is reading records from PostgreSQL and indexing them into `v2`, live business operations continue in parallel:
- Users create, edit, withdraw, and delete job postings.
- Candidates update profiles, request GDPR erasure, or hide information.
- Companies update subscription tiers and branding.

Without proper safeguards, a stale historical backfill batch could overwrite a newer update or resurrect an authoritative deletion.

---

## 2. Anti-Resurrection Tombstone Protection

To prevent resurrection of deleted entities during migration, `SearchBackfillOrchestrator` integrates with `SearchDataDeletionService` (Module 44):

```java
SearchDataDeletionService deletionService = deletionServiceProvider != null ? deletionServiceProvider.getIfAvailable() : null;
SearchEntityType entityType = mapFamilyToEntityType(family);

// Anti-resurrection safeguard: suppress tombstoned entities
if (deletionService != null && entityType != null && recordId != null && deletionService.isTombstoned(entityType, recordId, 0L)) {
    domainSkipped++;
    log.info("Suppressed tombstoned entity {} (id={}) during historical backfill", entityType, recordId);
    continue;
}
```

If an entity ID exists in `SearchTombstoneRepository` within its retention window (default 30 days):
- It is immediately skipped by the backfill worker.
- It is never written into the replacement index.
- The tombstone record remains authoritative across the migration window.

---

## 3. Versioning and Concurrency Invariants

Every `SearchDocumentEnvelope` carries:
- `aggregateVersion`: Monotonically increasing version counter from the domain aggregate.
- `updatedAt`: ISO 8601 UTC timestamp.

When Kafka CDC consumers index concurrent mutations:
1. They check `deletionService.isTombstoned(entityType, aggregateId, aggregateVersion)`.
2. Stale events with versions lower than the tombstone or existing document version are rejected.
3. Live dual-writing / CDC replay can be triggered during `RECONCILING` to catch up any mutations that landed between the start of backfill and cutover.

