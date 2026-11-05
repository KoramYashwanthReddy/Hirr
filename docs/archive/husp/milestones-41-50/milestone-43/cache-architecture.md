# HUSP Module 43 — Search Cache Architecture

## 1. Overview and Operational Principles

The Hirr Unified Search Platform (HUSP) serves high-concurrency recruitment queries across multiple business domains (Jobs, Candidates, Companies, Documents, Recruitment Content). In high-volume scenarios, repeated execution of full-text matching, facet aggregations, and multi-field scoring against authoritative databases and OpenSearch clusters imposes significant computational load and latency.

**Module 43** introduces a production-grade, multi-tier search caching subsystem engineered under four inviolable principles:
1. **Redis is a Cache, Never the Source of Truth**: Primary search queries and business entity mutations reside in PostgreSQL and OpenSearch. The cache merely mirrors read-optimized projections and envelopes.
2. **Pre-Read Authorization Guarantee**: Authorization is ALWAYS evaluated before cache lookup. No cached hit is served to an unauthenticated, unauthorized, or cross-tenant caller.
3. **Multi-Tier Caching Architecture**:
   - **Tier 1 (L1)**: Ultra-low latency, in-memory bounded local cache (`ConcurrentHashMap` with thread-safe eviction and TTL checks), serving hot queries within microsecond latency.
   - **Tier 2 (L2)**: Distributed Redis cache (`StringRedisTemplate`), shared across horizontal search service replicas with bounded timeouts and deterministic key prefixes.
4. **Graceful Fail-Safe Degradation**: In the event of a Redis outage, cluster partition, or connection timeout, the caching engine transparently degrades to L1 local memory and primary execution without failing user requests or bypassing security controls.

---

## 2. Component Architecture

```
                                    +-----------------------------------+
                                    |     Client / Frontend Caller      |
                                    +-----------------+-----------------+
                                                      |
                                                      v
                                    +-----------------------------------+
                                    |  GlobalSearchController (REST)    |
                                    |  - POST /api/v1/search            |
                                    |  - GET  /api/v1/search/facets     |
                                    +-----------------+-----------------+
                                                      |
                                        [1. Pre-Read Auth Check]
                                                      v
                                    +-----------------------------------+
                                    | UnifiedSearchRequestValidator     |
                                    | SearchAuthorizationService        |
                                    +-----------------+-----------------+
                                                      |
                                        [2. Key Fingerprint Calculation]
                                                      v
                                    +-----------------------------------+
                                    | SearchCacheKeyBuilder             |
                                    | Deterministic SHA-256 Filter Hash |
                                    +-----------------+-----------------+
                                                      |
                                        [3. Search Cache Lookup]
                                                      v
                                    +-----------------------------------+
                                    | DualTierSearchCacheManager        |
                                    +--------+-----------------+--------+
                                             |                 |
                          [Hit L1 (In-Memory)]                 [Miss L1, Check L2 (Redis)]
                                             |                 |
                                             v                 v
                                    +--------+--------+  +-----+------+
                                    | L1 Memory Cache |  |  L2 Redis  |
                                    +--------+--------+  +-----+------+
                                             |                 |
                     [Post-Deserialization Tenant/Auth Check]  |
                                             |                 |
                                             +--------+--------+
                                                      |
                                    (Cache Hit)       |       (Cache Miss / Fallback)
                                         +------------+------------+
                                         |                         |
                                         v                         v
                       +-------------------------------+   +-------------------------------+
                       | Serve Fast Cached Envelope    |   | QueryPlanner & OpenSearch     |
                       | (Zero DB / OpenSearch Load)   |   | Execution Adapter             |
                       +-------------------------------+   +---------------+---------------+
                                                                           |
                                                               [Store in L1 + L2]
                                                                           |
                                                                           v
                                                           +-------------------------------+
                                                           | Return Fresh Unified Response |
                                                           +-------------------------------+
```

---

## 3. Cache Tier Specifications

| Attribute | Tier 1: Local In-Memory Cache (L1) | Tier 2: Distributed Redis Cache (L2) |
| :--- | :--- | :--- |
| **Backing Store** | Thread-safe `ConcurrentHashMap` with capacity bounding | Redis cluster or standalone instance via Spring Data Redis |
| **Typical Latency** | `< 0.2 ms` | `1.5 ms – 5.0 ms` |
| **Default TTL** | Configurable via `hyrrapp.search.cache.default-ttl-seconds` (300s) | Configurable via `hyrrapp.search.cache.default-ttl-seconds` (300s) |
| **Facets TTL** | Configurable via `hyrrapp.search.cache.facets-ttl-seconds` (600s) | Configurable via `hyrrapp.search.cache.facets-ttl-seconds` (600s) |
| **Eviction Policy** | Bounded entry count (`maxL1Entries=1000`) with oldest expiration removal | Redis TTL expiration (`EXPIRE`) + pattern deletion on invalidation |
| **Scope** | JVM process local instance | Distributed across all `hyrrapp-search-service` replicas |
| **Resilience Mode** | Inherent fail-safe; memory bound prevents OOM | Bounded timeout (1500ms); connection failures fall back to L1/primary |

---

## 4. Key Architectural Invariants

1. **Pre-Read Authorization Invariant**: No cache read occurs prior to `UnifiedSearchRequestValidator.validate` and `SearchAuthorizationService.assertFacetAccess`. Unauthenticated or unauthorized callers receive immediate HTTP 401 or 403 responses without touching cache storage.
2. **Post-Deserialization Validation Invariant**: All cached entries are wrapped within a tamper-evident `SearchCacheEnvelope<T>`. When retrieved, `DualTierSearchCacheManager.deserializeAndValidate` verifies that the cached tenant ID matches the caller's tenant ID, and that privileged authorization tiers (`RECRUITER`, `ADMIN`) are never served to unprivileged callers (`USER`, `PUBLIC`).
3. **Deterministic Partitioning Invariant**: Cache keys deterministically encode the operation, tenant scope (`global` vs `t{tenantId}`), authorization tier (`PUBLIC`, `USER`, `RECRUITER`, `ADMIN`), requested domain scope, normalized query, and a SHA-256 fingerprint of all structured filters and pagination parameters.
4. **CDC Invalidation Invariant**: Any entity create, update, status change, or deletion processed by `SearchIngestionWorker` immediately purges affected domain and tenant search caches across all tiers.

