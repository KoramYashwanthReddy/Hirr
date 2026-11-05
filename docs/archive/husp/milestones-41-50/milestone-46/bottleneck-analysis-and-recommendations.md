# HUSP Module 46 — Bottleneck Analysis and Recommendations

## 1. Executive Summary

This deliverable analyzes system bottlenecks identified during Module 46 performance, capacity, and resilience testing, detailing architectural mitigations and capacity estimates.

---

## 2. Identified Bottlenecks & Analysis

### 2.1 First-Request JVM Cold-Start Latency
* **Symptom**: The first execution of complex endpoints (such as `POST /api/v1/search` or faceted search) requires 300–500 ms due to JVM classloading, Jackson bean serializer discovery, and Spring Data query metadata compilation.
* **Mitigation**: Warmup calls or ahead-of-time (AOT) readiness probes during application startup warm critical paths before routing production traffic. Subsequent requests execute in < 10 ms.

### 2.2 Uncached Facet Aggregation CPU Cost
* **Symptom**: When calculating term aggregations across dynamic unindexed text fields without caching, cold facet queries take ~8–15 ms compared to < 1 ms when served from L1 cache.
* **Mitigation**:
  - `DualTierSearchCacheManager` with 60s TTL reduces database load by > 90% for high-frequency search screens.
  - OpenSearch keyword subfields (`.keyword`) are used for facet aggregations rather than analyzed full-text fields.

### 2.3 Deep Pagination Offset Traversal
* **Symptom**: Requests with large offsets (`page > 50`) can cause high buffer scan overhead if offset limits are unbounded.
* **Mitigation**: Enforce strict architectural limits (`MAX_PAGE_SIZE = 50`, `MAX_RESULT_WINDOW = 10,000`). Clients requiring complete historical exports must use cursor-based or batch extraction rather than deep pagination.

---

## 3. Capacity and Scaling Recommendations

### 3.1 Tested Operating Points vs. Production Estimates
* **Empirical Tested Baseline (Local Test Environment)**:
  - Throughput: ~1,200 req/sec across 15 concurrent virtual workers.
  - Median latency: 1.45 ms (simple), 2.10 ms (multi-field), 9.85 ms (cross-domain unified).
  - Error rate: 0.00%.
* **Estimated Production Capacity (2 vCPU / 4 GB RAM per pod, 3-pod replica set)**:
  - Estimated sustained throughput: ~3,500 – 5,000 req/sec with active L1/L2 caching.
  - Expected P95 latency: < 35 ms under normal load.
  - Recommended OpenSearch cluster size: 3 dedicated data nodes with 1 primary + 1 replica shard per index family.

### 3.2 Recommended Operational Limits
1. Keep `spring.datasource.hikari.maximum-pool-size` scaled to `(core_count * 2) + effective_spindle_count` (recommended 20 in production).
2. Configure OpenSearch HTTP client keep-alive and connection pooling with 100 max connections per route.
3. Maintain L1 Caffeine cache bounded at 25,000 entries per pod.

