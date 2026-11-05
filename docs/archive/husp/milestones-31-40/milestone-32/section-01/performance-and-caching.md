# HUSP Module 32 — Performance and In-Memory Caching

## 1. Latency & Resource Optimization Strategies
Search autocomplete is called on almost every keystroke by active users. To maintain sub-50ms P95 latency and prevent backend saturation:

1. **Short-Query Fast Exit:**
   - Any query whose normalized length is less than `minQueryLength` (default: 2 characters) bypasses OpenSearch and database lookups entirely.
   - Returns an immediate empty response with $\approx 0\text{ ms}$ processing time.

2. **Input Truncation and Limits:**
   - Maximum query string length is capped at `maxQueryLength` (default: 100 characters). Queries exceeding this fail-fast with HTTP 400.
   - Result limit is bounded between 1 and `maxLimit` (default: 25, default requested limit: 10), preventing memory bloat.

3. **Prefix Fetch Size Bounding:**
   - OpenSearch queries use `fetchSize = Math.min(limit * 2, 50)`, ensuring index nodes return only candidate matches for prefix sorting.

## 2. In-Memory Concurrent Cache Architecture
- Configured via Spring `@ConfigurationProperties("hyrrapp.search.autocomplete")`.
- Default properties:
  ```yaml
  hyrrapp:
    search:
      autocomplete:
        min-query-length: 2
        max-query-length: 100
        default-limit: 10
        max-limit: 25
        cache-enabled: false
        cache-ttl-seconds: 60
        max-cache-entries: 500
  ```
- **Partitioned Cache Key:**
  ```
  cacheKey = normQuery + "|" + domainFilter + "|" + effectiveTenantId + "|" + candidateAccess
  ```
  Partitioning prevents cross-tenant or cross-role cache poisoning.
- **Safe Eviction:** When the cache reaches `maxCacheEntries`, expired keys are cleared to enforce strict memory bounds.

