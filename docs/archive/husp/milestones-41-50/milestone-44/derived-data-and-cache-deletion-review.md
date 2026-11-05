# HirrApp Unified Search Platform (HUSP) — Module 44
## Derived Data and Multi-Tier Cache Deletion Review

### 1. Multi-Tier Cache Invalidation Lifecycle
In Module 43, HUSP established a two-tier caching topology:
- **Tier 1 (L1)**: High-speed, local in-memory Caffeine cache (sub-millisecond reads).
- **Tier 2 (L2)**: Distributed Redis cache with Jackson polymorphism and tenant-keyed envelopes.

When authoritative deletions occur, failing to invalidate cached search responses creates serious security vulnerabilities: deleted job postings, removed salary figures, or erased candidate profiles would continue to be served to searchers from cache!

---

### 2. Deletion Propagation Protocol

```
+------------------------------------------------------------------------------------------------------+
|                                  COORDINATED DELETION PROPAGATION                                    |
+------------------------------------------------------------------------------------------------------+
|  AUTHORITATIVE EVENT  | DERIVED STORAGE ACTION           | CACHE INVALIDATION HOOK                   |
+-----------------------+----------------------------------+-------------------------------------------+
|  Job Deleted          | - OpenSearch: DELETE jobs-search | - L1 Eviction: domain='job'               |
|                       | - PostgreSQL: DELETE projection  | - L2 Redis: scan & delete tenant/domain   |
|                       | - Tombstone: search_tombstones   | - Metrics: cache_evictions_domain         |
+-----------------------+----------------------------------+-------------------------------------------+
|  Candidate Deleted /  | - OpenSearch: DELETE candidates  | - L1 Eviction: domain='candidate'         |
|  User GDPR Erasure    | - PostgreSQL: DELETE projection  | - L2 Redis: scan & delete candidate domain|
|                       | - History: DELETE user searches  | - History Cache: clear user suggestions   |
+-----------------------+----------------------------------+-------------------------------------------+
|  Tenant Offboarded    | - OpenSearch: DELETE all tenant  | - L1 Eviction: all tenant keys            |
|                       |   jobs and documents             | - L2 Redis: scan & delete tenant prefix   |
|                       | - PostgreSQL: DELETE tenant data | - Popular queries: delete tenant records  |
|                       | - Company: DELETE projection     |                                           |
+------------------------------------------------------------------------------------------------------+
```

---

### 3. Verification of Invalidation Execution

#### 3.1 Domain-Specific Eviction
In `DefaultSearchDataDeletionService`:
```java
private boolean invalidateCache(SearchEntityType entityType, Long tenantId) {
    if (cacheServiceProvider == null) return false;
    SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
    if (cacheService != null) {
        if (entityType != null) {
            cacheService.evictByDomain(entityType.getCode(), tenantId);
        }
        if (tenantId != null) {
            cacheService.evictByTenant(tenantId);
        }
        return true;
    }
    return false;
}
```
- When a `job` is deleted, `cacheService.evictByDomain("job", tenantId)` purges cached job result sets across both L1 and L2 caches.
- If the job had an associated `tenantId`, `cacheService.evictByTenant(tenantId)` ensures company-specific facet and document caches are invalidated immediately.

#### 3.2 Automated Verification Evidence
In `SearchSecurityAndPrivacyIntegrationTest` and `SearchDataDeletionServiceTest`:
- Verified that calling `deleteEntity(JOB, 501L, 10L, 5L, "JOB_CLOSED")` invokes `cacheService.evictByDomain("job", 10L)` and `cacheService.evictByTenant(10L)`.
- Verified that subsequent search requests for the deleted entity do not hit stale cache envelopes.
- Verified that user GDPR erasure evicts candidate caches and deletes user history.
- Verified that tenant offboarding evicts all cached queries for that tenant ID.

