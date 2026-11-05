# HUSP Module 43 — Search Cache Invalidation Design

## 1. Overview and Invalidation Objectives

A search cache without timely, granular invalidation quickly serves stale or deleted recruitment data, risking privacy violations and poor candidate experiences. Module 43 couples automated event-driven invalidation with explicit administrative controls to ensure cache coherence across all tiers.

---

## 2. Invalidation Mechanisms

### 2.1 Event-Driven CDC Invalidation (Kafka Ingestion)

When business entities change in authoritative PostgreSQL services, events are published to Kafka topics (`husp.events.jobs.v1`, `husp.events.candidates.v1`, etc.).
`SearchIngestionWorker` consumes these events and executes OpenSearch updates.

Upon successful index write or delete:
1. `SearchIngestionWorker.triggerCacheInvalidation(entityType, tenantId)` is triggered.
2. `cacheService.evictByDomain(entityType.getCode(), tenantId)` purges all cached searches referencing that entity type within the tenant scope.
3. `cacheService.evictByTenant(tenantId)` purges tenant-scoped aggregations, facets, and typeahead caches.

```
+---------------------------------------------------------------+
|  Kafka Change Event (e.g. Job #101 Deleted for Tenant #10)    |
+-------------------------------+-------------------------------+
                                |
                                v
+---------------------------------------------------------------+
|  SearchIngestionWorker                                        |
|  - Removes document from OpenSearch index alias               |
|  - Records idempotency event in inbox table                   |
|  - Triggers triggerCacheInvalidation(SearchEntityType, Long)  |
+-------------------------------+-------------------------------+
                                |
                                v
+---------------------------------------------------------------+
|  DualTierSearchCacheManager                                   |
|  1. L1 Local In-Memory Eviction:                              |
|     Iterates ConcurrentHashMap keys matching:                 |
|     - contains(":job:") or contains(":all:")                  |
|     - contains(":t10:")                                       |
|  2. L2 Redis Distributed Eviction:                            |
|     Executes pattern delete: "hyrrapp:search:*t10*job*"       |
|  3. Metrics update: increments evictions counter              |
+---------------------------------------------------------------+
```

### 2.2 Governance & Policy Mutation Invalidation

When a platform administrator modifies search governance parameters (e.g., changing max query length, adjusting timeout thresholds, or reconfiguring index family parameters via `PUT /api/v1/search/admin/governance/policies`):
- `SearchPlatformAdminController.updatePolicies(...)` executes.
- Invokes `cacheService.clearAll()` to purge all cached searches across all tiers.
- Ensures all subsequent searches strictly adhere to updated policies.

### 2.3 Administrative Eviction Endpoints

Module 43 provides dedicated REST endpoints under `/api/v1/search/admin/cache` restricted to `ROLE_ADMIN` and `ROLE_SUPER_ADMIN`:

1. **Targeted Domain Eviction**:
   - `POST /api/v1/search/admin/cache/evict?domain=job&tenantId=10`
   - Selectively purges cached queries and facets for a domain and tenant without impacting other domains.
2. **Emergency Global Cache Purge**:
   - `POST /api/v1/search/admin/cache/clear`
   - Immediately wipes all L1 and L2 cache entries across the platform during critical deployments or maintenance.

