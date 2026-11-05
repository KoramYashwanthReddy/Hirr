# Module 37 — Cross-Service Consistency and Read-After-Write

## 1. Overview

A critical issue in distributed SaaS systems is the "read-your-own-writes" race condition. When a user mutates a resource (e.g. edits a job posting or updates their subscription) and immediately refreshes the page, reading from a distributed cache that has not yet completed invalidation yields stale data.

This document describes the **Read-After-Write Consistency Engine** and version watermark protections implemented in Module 37.

---

## 2. Versioned Cache Wrapper Architecture

Cached objects subject to consistency requirements are stored using `VersionedCacheWrapper`:

```java
public static class VersionedCacheWrapper implements Serializable {
    private Object data;
    private Long version;
    private Long cachedAtEpochMs;
}
```

When reading an entity, callers may provide an `expectedVersion`:
```java
CacheReadResult<T> getOrLoadWithVersion(
    String namespace,
    String resourceKey,
    String tenantId,
    Long expectedVersion,
    Class<T> type,
    Supplier<Optional<T>> dbLoader
);
```

---

## 3. Stale-Write Race Suppression Workflow

```mermaid
flowchart TD
    ReadReq[Read Request with expectedVersion V_exp] --> ReadRedis[Read from Redis]
    ReadRedis --> HitCheck{Cache Hit?}
    HitCheck -- NO --> LoadDB[Execute DB Loader & Store in Redis]
    HitCheck -- YES --> VersionCheck{Cached V_cache >= V_exp?}
    VersionCheck -- YES --> ReturnCache[Return Valid Cache Hit]
    VersionCheck -- NO --> StaleDetected[Log Stale Hit & Suppress Cache Hit]
    StaleDetected --> LoadDBFresh[Query PostgreSQL for Fresh State]
    LoadDBFresh --> UpdateRedis[Update Redis with New Version]
    UpdateRedis --> ReturnFresh[Return Fresh Entity]
```

### Operational Behavior:
1. If $V_{cache} \ge V_{exp}$: The cached entry is current and returned immediately as a cache hit.
2. If $V_{cache} < V_{exp}$: A concurrent write occurred after the cache entry was created. The cache hit is **suppressed**, a warning metric `hyrrapp.cache.stale.suppressed.total` is incremented, and the canonical PostgreSQL database is queried for fresh data.
3. The newly queried state is stored in Redis, restoring consistency for all subsequent cluster reads.

---

## 4. Out-of-Order Invalidation Protection

In high-concurrency environments, network delays can cause invalidation events to arrive out of order (e.g., version 2 arrives before version 1).
If version 1 were processed after version 2, it would wipe the freshly populated cache or apply stale metadata.

### Watermark Mechanism:
- `CrossServiceCacheInvalidationServiceImpl` maintains an in-memory watermark `ConcurrentHashMap<String, Long> resourceVersionWatermark`.
- If an invalidation event arrives with $V_{event} < V_{watermark}$, the event status is marked as `SUPPRESSED`:
  ```text
  Suppressing out-of-order invalidation for [JOB:99]: event version 1 < watermark 2
  ```
- This guarantees cache invalidation operations are monotonic and idempotently ordered.

