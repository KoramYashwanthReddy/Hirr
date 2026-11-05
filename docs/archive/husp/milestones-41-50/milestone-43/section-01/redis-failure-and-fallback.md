# HUSP Module 43 — Redis Failure, Resilience, and Fallback Strategy

## 1. Resilience Philosophy

In enterprise cloud environments, distributed caches encounter network partitions, DNS timeouts, cluster failovers, and out-of-memory restarts. Under the HirrApp Unified Search Platform (HUSP) architecture, **a cache failure must never cause an application outage or data corruption**.

The caching subsystem is engineered for complete fault tolerance:
1. When Redis is healthy, requests benefit from multi-tier caching (L1 local + L2 Redis).
2. When Redis experiences high latency or outage, calls degrade gracefully to L1 in-memory caching and primary database / OpenSearch execution.
3. User searches continue to execute seamlessly, and security boundaries remain completely intact.

---

## 2. Failure Handling Mechanisms

### 2.1 Bounded Redis Timeouts
`SearchCacheProperties` configures a hard connection and command timeout (`redisTimeoutMs=1500`, default 1.5 seconds).
If Redis fails to respond within 1500ms, the command aborts rather than exhausting server worker threads.

### 2.2 Exception Isolation & Safe Fallback
All calls to `StringRedisTemplate` inside `DualTierSearchCacheManager` are wrapped in guarded `try-catch` blocks:
- `get(key)`: If `RedisConnectionFailureException`, `QueryTimeoutException`, or serialization failure occurs, the manager logs a warning, increments the `l2Fallbacks` metric, and falls back to primary execution.
- `put(key, value)`: If Redis write fails, the entry is still preserved in L1 memory; failure is logged and fallback metric is recorded without interrupting the user response.
- `evict(key)` / `evictByDomain`: If Redis delete fails, L1 is still evicted locally, failure is logged, and background retries or TTL expiration clean up stale Redis keys.

```java
try {
    String json = redisTemplate.opsForValue().get(key);
    ...
} catch (Exception ex) {
    metrics.recordL2Fallback();
    log.warn("Redis L2 cache read failed for key='{}': {}. Falling back safely.", key, ex.getMessage());
}
```

### 2.3 Hermetic Testing & Non-Redis Environments
In unit tests, CI pipelines, or local developer workstations where Redis is disabled (`hyrrapp.search.cache.redis-enabled=false`):
- `SearchCacheRedisConfiguration` stays dormant.
- `DualTierSearchCacheManager` operates exclusively on L1 local in-memory caching.
- Zero mock servers or external containers are required for tests to run and pass.

---

## 3. Resilience Metrics & Observability

`SearchCacheMetrics` exposes dedicated metrics to alert operators of Redis anomalies:

| Metric | Getter Method | Description |
| :--- | :--- | :--- |
| **`hits`** | `getHits()` | Total cache hits across all tiers |
| **`misses`** | `getMisses()` | Total cache misses |
| **`l1Hits`** | `getL1Hits()` | Hits served from local in-memory cache |
| **`l2Hits`** | `getL2Hits()` | Hits served from distributed Redis cache |
| **`l2Fallbacks`** | `getFallbacks()` | Number of times Redis read/write failed and gracefully degraded |
| **`serializationErrors`**| `getSerializationErrors()` | Number of corrupted or incompatible cache entries intercepted |
| **`hitRate`** | `getHitRate()` | Cache hit ratio (`hits / (hits + misses)`) |

These metrics are queryable via `GET /api/v1/search/admin/cache/metrics` by platform administrators and can be wired into Prometheus / Micrometer scrape targets.

---

## 4. Verification Evidence

In `DualTierSearchCacheManagerTest.testRedisFailureGracefulDegradation`:
- Simulated an active `RedisConnectionFailureException("Redis connection refused")`.
- Asserted that `cacheManager.get(...)` executed cleanly without throwing exceptions.
- Verified that `cacheManager.getMetrics().getFallbacks()` incremented.
- Confirmed that search operations continue uninterrupted.

