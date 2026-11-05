# HUSP Module 52 — Cache Recovery and Rewarming

## 1. The Cache Danger During Disaster Recovery

The HUSP search platform relies on a dual-tier caching topology:
- **L1 Cache**: In-process near-cache (Guava Cache / Caffeine) embedded in each application pod for sub-millisecond query results.
- **L2 Cache**: Shared distributed Redis cluster storing serialized search results, aggregations, and query token representations.

### The Stale / Ghost Cache Hazard
When an index is recovered, reconstructed, or rolled back to an earlier state, **cached query results are immediately invalid**. If caches are not evicted synchronously with the alias cutover:
1. End-users querying candidates will receive stale results containing deleted or modified records.
2. PII deleted under GDPR tombstones may still be returned from cache keys.
3. Inconsistent views appear across different application pods due to unsynchronized L1 caches.

---

## 2. Coordinated Cache Purge Protocol

During disaster recovery cutover or rollback, `SearchDisasterRecoveryService` executes mandatory eviction across both tiers:

```java
// Synchronous cache purge during cutover or rollback
if (searchCacheService != null) {
    log.info("Executing comprehensive dual-tier cache eviction for family: {}", plan.getIndexFamily());
    searchCacheService.evictAll();
}
```

### Eviction Semantics:
1. **L1 Local Eviction**: Clears in-memory maps in the local JVM. In a multi-instance deployment, a Redis Pub/Sub invalidation message (`hyrrapp.search.cache.invalidation`) broadcasts cache clear events to all running backend instances.
2. **L2 Redis Eviction**: Executes pattern deletion for keys matching `search:query:*`, `search:facet:*`, and `search:agg:*`.

---

## 3. Cache Rewarming Strategy

Post-recovery, a cold cache can cause sudden latency spikes (cache stampede / thundering herd) when high-volume recruiter queries hit OpenSearch directly. HUSP implements a controlled, asynchronous rewarming strategy:

```
[ Recovery Cutover Completed ]
             |
             v
[ Atomic Cache Eviction (L1 + L2) ]
             |
             v
[ Async Cache Rewarmer Triggered ]
             |
             +---> Top 50 Common Recruiter Queries (e.g., "Software Engineer", "Active Candidates")
             +---> System Status / Default Facet Queries
             +---> Tenant Active Job Requisition Lists
             |
             v
[ Queries Executed in Background with System Principal ]
             |
             v
[ Redis L2 Cache Rewarmed Seamlessly ]
```

### Safety Rules for Rewarming:
- Rewarming must use an internal system identity (`ROLE_SYSTEM`) with strict tenant boundaries.
- Rewarming runs at throttled concurrency (max 4 concurrent worker threads) to prevent overwhelming the newly recovered OpenSearch cluster.
- In degraded business continuity mode, cache rewarming is disabled to protect PostgreSQL from unnecessary load.

