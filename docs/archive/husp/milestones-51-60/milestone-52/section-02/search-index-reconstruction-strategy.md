# HUSP Module 52 — Search Index Reconstruction Strategy

## 1. Reconstruction from Authoritative Projections

When an OpenSearch index is accidentally deleted, corrupted, or when recovering from an authoritative database restore, **the most reliable, mathematically sound method of recovery is Full Projection Reconstruction from PostgreSQL**.

### Why Reconstruction is Superior to Snapshot Restore
- **Guaranteed Zero Data Loss**: Direct extraction from PostgreSQL captures 100% of current live state.
- **Strict Tombstone Enforcement**: Active tombstones (`SearchTombstone`) in PostgreSQL are natively queried during projection construction; deleted candidates are filtered out at source.
- **Index Definition Freshness**: The index is rebuilt using current mapping definitions and analyzer configurations, preventing schema skew.

---

## 2. The Reconstruction Pipeline Architecture

The reconstruction process is orchestrated by `SearchDisasterRecoveryService` collaborating with `SearchBackfillOrchestrator` and `SearchBatchIndexer`:

```
[ PostgreSQL Authoritative Tables ]
               |
               v
  (Page-by-page streaming query)
               |
               v
[ Projection Envelope Generator ] <--- [ SearchTombstone Repository ]
(Candidate / Job Projections)          (Suppress any matching tombstoned entities)
               |
               v
[ SearchBatchIndexer ]
               |
               v
[ Isolated Target Index: hirrapp_candidates_dr_... ]
               |
               v
[ Consistency Verification Gate ]
(Verify DB Live Count - Tombstone Count == Recovered Index Count)
               |
               v
[ Atomic Alias Cutover ]
```

---

## 3. High-Throughput Rebuild Mechanics

To minimize RTO during full reconstruction:
1. **Target Index Configuration**:
   - `index.refresh_interval`: Set to `-1` (disabled) during bulk load.
   - `index.number_of_replicas`: Set to `0` during bulk load.
2. **Batch Processing**:
   - Data is fetched from PostgreSQL in keyset-paginated slices of 1,000 entities.
   - Projections are formatted and indexed via bulk HTTP requests (`_bulk`).
3. **Post-Load Finalization**:
   - Reset `index.refresh_interval` to `1s`.
   - Restore `index.number_of_replicas` to `1` (or cluster default).
   - Trigger explicit `_refresh` and `_forcemerge?max_num_segments=1`.

---

## 4. Tombstone Filtering Guarantee

```java
// Authoritative check during projection generation
if (tombstoneRepository.existsByTenantIdAndEntityFamilyAndEntityId(tenantId, family, entityId)) {
    log.info("Suppressing tombstoned entity during DR rebuild: family={}, id={}", family, entityId);
    continue; // Record skipped; never written to recovered index
}
```

This absolute guarantee prevents resurrection of GDPR/CCPA erased records, eliminating regulatory exposure during disaster recovery operations.

