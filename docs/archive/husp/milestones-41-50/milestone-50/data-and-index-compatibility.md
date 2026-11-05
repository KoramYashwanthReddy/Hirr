# Hirr Unified Search Platform (HUSP) — Module 50: Database and Search-Index Compatibility

## 1. Multi-Store Compatibility Lifecycle

Deployments across the HUSP ecosystem interact with four distinct data stores. Compatibility guarantees must be preserved across software version transitions.

```
       [Application Version N]           [Application Version N+1]
                  │                                  │
    ┌─────────────┼─────────────┐      ┌─────────────┼─────────────┐
    ▼             ▼             ▼      ▼             ▼             ▼
[PostgreSQL] [OpenSearch]    [Redis] [PostgreSQL] [OpenSearch]    [Redis]
 (Schema)     (Mappings)     (Cache)  (Schema)     (Mappings)     (Cache)
```

---

## 2. Store-by-Store Compatibility Requirements

### 2.1 PostgreSQL (Authoritative Store)
- **Schema Evolution Pattern**: Expand-and-Contract (Additive only).
- **Rules**:
  1. Never drop or rename active columns in a single release.
  2. DDL scripts (`schema.sql`) use idempotent statements: `CREATE TABLE IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`.
  3. New columns must be nullable or provide default values to maintain backward compatibility with running instances.
  4. Authoritative entities cannot be reset or truncated during release.

### 2.2 OpenSearch 2.x (Derived Indices)
- **Index Aliasing**: Clients query stable index aliases (`husp-job-search-v1`, `husp-company-search-v1`, etc.) rather than physical index names.
- **Mapping Evolution**:
  1. Additive fields (new properties) are supported dynamically or via mapping updates.
  2. Incompatible mapping changes (field type changes, analyzer alterations) require zero-downtime reindexing via alias swapping (covered in Module 51).
  3. Physical indices must not be deleted or recreated during application deployment.

### 2.3 Redis (Ephemeral Cache)
- **Serialization Safety**:
  1. Cached envelopes (`SearchCacheEnvelope`) contain serialization version numbers.
  2. Cache keys are namespaced by tenant and authorization tier (`hyrrapp:search:*:t{tenantId}:*`).
  3. Incompatible data structures trigger cache eviction (`cacheService.clearAll()`) during release/rollback to prevent class cast exceptions.
  4. Redis contains ephemeral search caches only; data loss in Redis is non-fatal and falls back to database/OpenSearch retrieval.

### 2.4 Kafka (CDC Event Backbone)
- **Producer / Consumer Contract**:
  1. Outbox events adhere to canonical event schemas (`SearchOutboxEvent`, `JobEvent`, `CompanyEvent`, etc.).
  2. Ingestion worker ignores unknown payload fields (`DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES=false`).
  3. Aggregate version tracking (`aggregateVersion`) prevents stale event replay from overwriting newer updates.
  4. Deletion tombstones in `SearchTombstoneRepository` prevent zombie record resurrection during Kafka consumer rebalances.

