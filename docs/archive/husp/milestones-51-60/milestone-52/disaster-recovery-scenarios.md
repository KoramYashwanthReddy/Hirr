# HUSP Module 52 — Disaster Recovery Scenarios

## 1. Scenario Taxonomy

HUSP explicitly defines and models eight distinct failure scenarios in `SearchRecoveryScenario`:

```
+------------------------------------------------------------------------+
|                      SearchRecoveryScenario Taxonomy                   |
+------------------------------------------------------------------------+
| 1. INDEX_ACCIDENTAL_DELETION       | 5. REDIS_CACHE_CORRUPTION         |
| 2. INDEX_CORRUPTION                | 6. POSTGRESQL_SOURCE_RESTORATION  |
| 3. OPENSEARCH_INFRASTRUCTURE_OUTAGE| 7. INTERRUPTED_MIGRATION          |
| 4. SYNC_BACKLOG_DESYNCHRONIZATION  | 8. FAILED_SNAPSHOT_RESTORATION    |
+------------------------------------------------------------------------+
```

---

## 2. Detailed Scenario Analysis & Recovery Procedures

### Scenario 1: Accidental Index Deletion (`INDEX_ACCIDENTAL_DELETION`)
- **Trigger**: An administrative error, automated script bug, or misconfigured API call deletes a physical index (e.g., `DELETE /hirrapp_candidates_v1`).
- **Impact**: All search requests for the family fail with 404 IndexNotFound.
- **Immediate Action**: Activate Degraded Business Continuity mode (`setDegradedModeActive(true)`), routing read queries to PostgreSQL projections.
- **Recovery Procedure**:
  1. Trigger Preflight Dependency Check (`executePreflightCheck()`).
  2. Create recovery plan with `SearchRecoveryScenario.INDEX_ACCIDENTAL_DELETION`.
  3. Reconstruct new physical index (`hirrapp_candidates_dr_...`) from PostgreSQL projections with tombstone filtering.
  4. Verify consistency gate (`GATE_PASSED`).
  5. Atomically point search alias (`hirrapp_candidates_search`) to recovered index.
  6. Purge caches and disable degraded mode.

### Scenario 2: Index Corruption (`INDEX_CORRUPTION`)
- **Trigger**: Hardware disk failure, bad Lucene segment merge, or unrecoverable shard corruption in OpenSearch.
- **Impact**: Queries against affected shards return 500 internal errors or partial, scrambled results.
- **Recovery Procedure**:
  1. Isolate corrupted index by marking state `FAILED` in `SearchIndexRegistry`.
  2. Provision a new clean physical index.
  3. Rebuild from authoritative PostgreSQL projections.
  4. Swap alias atomically; delete corrupted index after cutover.

### Scenario 3: OpenSearch Infrastructure Outage (`OPENSEARCH_INFRASTRUCTURE_OUTAGE`)
- **Trigger**: Complete OpenSearch cluster unavailability (network partition, cloud region outage, master node quorum loss).
- **Impact**: 100% of OpenSearch search queries fail.
- **Immediate Action**: `SearchDisasterRecoveryService.setDegradedModeActive(true)`.
- **System Behavior**: Recruiter searches automatically switch to `LocalProjectionSearchEngine`. Search functionality remains available using SQL queries against PostgreSQL relational views.
- **Recovery Procedure**:
  1. Restore or re-provision OpenSearch cluster infrastructure.
  2. Verify preflight checks pass against restored cluster.
  3. Rebuild indices and verify consistency.
  4. Deactivate degraded mode.

### Scenario 4: Sync Backlog Desynchronization (`SYNC_BACKLOG_DESYNCHRONIZATION`)
- **Trigger**: Extended Kafka consumer lag, network failure between ingestion service and OpenSearch, or poison pill messages.
- **Impact**: Search results reflect outdated candidate/job information.
- **Recovery Procedure**:
  1. Measure lag delta via `SearchRecoveryPreflightReport`.
  2. If delta is small (< 1,000), pause consumer and let queue drain.
  3. If delta is large or unrecoverable, run background differential reconciliation between PostgreSQL `updated_at` timestamps and OpenSearch index timestamps.

### Scenario 5: Redis Cache Corruption (`REDIS_CACHE_CORRUPTION`)
- **Trigger**: Deserialization errors, memory corruption, or cache-poisoning attack.
- **Impact**: Search returns 500 errors on cache reads or displays wrong tenant data.
- **Recovery Procedure**:
  1. Call `searchCacheService.evictAll()`.
  2. Flushes both local Guava cache and remote Redis cluster keys under `search:*`.
  3. Cache-aside architecture automatically repopulates cache from OpenSearch.

### Scenario 6: PostgreSQL Source Restoration (`POSTGRESQL_SOURCE_RESTORATION`)
- **Trigger**: Relational database rolled back to earlier PITR snapshot.
- **Impact**: OpenSearch index contains phantom data that does not exist in restored database.
- **Recovery Procedure**:
  1. Mandatory full rebuild of all OpenSearch index families from the restored PostgreSQL database.
  2. Enforce tombstones.
  3. Execute atomic cutover.

### Scenario 7: Interrupted Migration (`INTERRUPTED_MIGRATION`)
- **Trigger**: Failure during Module 51 zero-downtime index migration (node crash during dual-write).
- **Recovery Procedure**:
  1. Execute safe rollback: point search alias back to previous stable source index.
  2. Drop incomplete target index.
  3. Clean up migration plan and evict caches.

### Scenario 8: Failed Snapshot Restoration (`FAILED_SNAPSHOT_RESTORATION`)
- **Trigger**: Restoring OpenSearch snapshot fails midway due to repository corruption or shard mismatch.
- **Recovery Procedure**:
  1. Abort snapshot restore.
  2. Pivot recovery plan to Full PostgreSQL Projection Reconstruction.
  3. Complete rebuild and verify consistency gate.

