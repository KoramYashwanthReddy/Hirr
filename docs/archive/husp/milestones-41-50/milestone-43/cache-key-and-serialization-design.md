# HUSP Module 43 — Search Cache Key & Serialization Design

## 1. Cache Key Strategy and Construction

Cache keys must be collision-resistant, deterministic, and securely partitioned across tenant boundaries and authorization levels.

### 1.1 Canonical Key Syntax

```
{prefix}{operation}:{tenantScope}:{authTier}:{domainScope}:{normalizedQuery}:{filterFingerprint}
```

Where:
- `{prefix}`: Configured global namespace, defaulting to `hyrrapp:search:`
- `{operation}`: Search operation type:
  - `unified`: Multi-category structured search (`POST /api/v1/search`)
  - `facets`: Facet and aggregation search (`GET /api/v1/search/facets`)
  - `ac` / `typeahead`: Fast autocomplete prefix matching
  - `suggest`: Suggestion queries
- `{tenantScope}`: Tenant isolation identifier:
  - `global`: Public or non-tenant specific requests
  - `t{tenantId}`: Specific tenant scope (e.g. `t10`, `t20`)
- `{authTier}`: Effective authorization level: `PUBLIC`, `USER`, `RECRUITER`, or `ADMIN`
- `{domainScope}`: Comma-separated sorted domain codes (e.g. `company,job`) or `all`
- `{normalizedQuery}`: Trimmed, whitespace-collapsed, lowercased matching query text
- `{filterFingerprint}`: Deterministic SHA-256 hex hash (first 8 bytes) of all applied filters, sort option, page number, and page size

### 1.2 Deterministic Filter Fingerprinting

Filters can be specified in any order in HTTP request payloads. To prevent cache misses due to key ordering differences, `SearchCacheKeyBuilder` normalizes filter parameters:
1. Sorts all filter map keys lexicographically.
2. Canonicalizes filter values into a deterministic string representation: `s={sort}&p={page}&sz={size}&key1=val1;key2=val2;`.
3. Computes the SHA-256 digest of the canonical string and encodes the first 8 bytes as a hexadecimal string.

Example:
```
Request: query="Platform Architect", entityTypes=["job"], sort="relevance", page=0, size=20, filters={"location":"Remote", "department":"Engineering"}
Cache Key: hyrrapp:search:unified:t10:RECRUITER:job:platform architect:3a8f190e
```

---

## 2. Envelope Serialization Design

Search result payloads are encapsulated within `SearchCacheEnvelope<T>` before writing to cache.

### 2.1 Envelope Schema

```json
{
  "schemaVersion": 1,
  "cacheKey": "hyrrapp:search:unified:t10:RECRUITER:job:platform architect:3a8f190e",
  "authTier": "RECRUITER",
  "tenantId": 10,
  "cachedAtEpochMs": 1793577600000,
  "ttlSeconds": 300,
  "payload": {
    "correlationId": "8f3b2075-01e4-41d3-9bc4-b78864f1c1f7",
    "query": "Platform Architect",
    "requestedEntityTypes": ["job"],
    "executionStatus": "SUCCESS",
    "totalCount": 1,
    "categories": { ... }
  }
}
```

### 2.2 Security Benefits of the Envelope

1. **Tamper Detection**: Key properties (`tenantId`, `authTier`, `cachedAtEpochMs`) are serialized alongside the business payload.
2. **Post-Deserialization Boundary Check**: When reading from cache, `DualTierSearchCacheManager` verifies that the caller's tenant context matches the envelope's `tenantId`, and caller's authorization tier satisfies `authTier`. If any discrepancy is found, the cache hit is rejected immediately, returning an empty optional.
3. **Correlation ID Rehydration**: On cache hits, `DefaultUnifiedSearchExecutionAdapter` preserves the fresh `correlationId` of the current request using `cachedResponse.toBuilder().correlationId(effectiveCriteria.getCorrelationId()).build()`, maintaining distributed tracing fidelity across calls.

