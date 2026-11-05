# HUSP Module 81: Redis Caching Performance

## 1. Caching Strategy and Overhead Evaluation

Module 81 measures the exact latency contribution of Redis distributed caching across the recruitment search pipeline:
* **Cache Read Stage (`CACHE_LOOKUP`)**: Measuring round-trip time to fetch pre-computed search result keys or facet aggregations.
* **Cache Hit vs Miss Telemetry**: Quantifying cache hit ratios (target: &ge; 40% for repeat queries, popular job title searches).
* **Serialization/Deserialization Cost**: Ensuring cache serialization overhead (`Jackson2JsonRedisSerializer`) remains below 2ms per payload.

## 2. Key Eviction and TTL Sizing

* **Short-Lived Fast Search Cache (TTL: 60s)**: High-frequency search results for public job listings where rapid updates (e.g., job closed, filled) must be visible within one minute.
* **Facet and Suggestion Cache (TTL: 300s)**: Skill suggestions, location taxonomy, and facet value distributions.
* **Deterministic Cache Keys**: Cache keys incorporate query text hash, role filter, location filter, pagination offsets, and tenant ID:
  `husp:search:{domain}:{tenantId}:{md5(normalizedQueryAndFilters)}`

## 3. Negative Cache Protection

To prevent cache stampedes on zero-result or rare queries, empty result sets are cached with a shortened TTL (30s) to avoid repeated expensive database scans while preventing stale empty results from lingering.

