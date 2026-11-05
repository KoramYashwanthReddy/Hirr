# Module 51 — Cache and Application Runtime Compatibility (Scope I)

## 1. Dual-Tier Cache Lifecycle During Index Migration

HUSP employs a two-tier caching architecture:
- **L1 Cache**: In-process Caffeine memory cache with rapid TTL (1–5 minutes).
- **L2 Cache**: Distributed Redis cluster partitioned by tenant ID, user role, and entity type.

During index migration:
- While backfill is running, active queries read from `v1` and populate cache keys normally.
- The replacement index (`v2`) is not serving search queries, so no cache entries exist for `v2`.

---

## 2. Invalidation Protocol Upon Cutover and Rollback

When cutover or rollback executes in `SearchIndexMigrationService`:
```java
private void evictSearchCaches(String reason) {
    if (cacheServiceProvider != null) {
        SearchCacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService != null) {
            try {
                cacheService.clearAll();
                log.info("Evicted search cache tiers following index lifecycle operation: {}", reason);
            } catch (Exception e) {
                log.warn("Search cache eviction encountered notice: {}", e.getMessage());
            }
        }
    }
}
```

### Consequences:
1. All L1 Caffeine in-memory entries across active pods are invalidated.
2. All L2 Redis search facet, suggestion, and document cache keys are purged.
3. Subsequent searches hit OpenSearch `v2` directly, repopulating caches with the latest schema structures and document representations.
4. Prevents stale responses referencing outdated attribute schemas or deleted documents.

