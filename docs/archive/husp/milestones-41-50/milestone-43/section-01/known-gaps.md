# HUSP Module 43 — Known Gaps & Future Roadmap Boundaries

## 1. Context & Scope Boundaries

Module 43 strictly implemented **Search Caching and Cache Invalidation** within the established 60-module roadmap of the Hirr Unified Search Platform (HUSP).

To maintain strict modular isolation and prevent scope creep:
- No features designated for Module 44 (*Search Security, Privacy, and Data Deletion*) or later modules were implemented.
- No modifications were made to downstream microservices outside `hyrrapp-search-service`.
- No speculative AI, semantic vector caching, or LLM enhancements were introduced.

---

## 2. Identified Operational Considerations & Gaps

### 2.1 Redis Cluster Pub/Sub for Invalidation Synchronization
- **Current Behavior**: When an ingestion event occurs on an instance, it evicts the keys in its local L1 cache and deletes the corresponding keys in distributed Redis (L2). Other replica instances retain entries in their local L1 caches until the L1 TTL expires (max 300 seconds) or until L1 capacity evicts them.
- **Future Enhancement**: In a multi-replica deployment with very high write frequency, a Redis Pub/Sub topic (e.g. `husp:cache:invalidation`) can broadcast local L1 invalidation events across all search service pods.

### 2.2 Redis SCAN vs KEYS in Massive Datasets
- **Current Behavior**: For tenant and domain pattern evictions, `DualTierSearchCacheManager` uses `redisTemplate.keys(pattern)`. On medium-scale Redis instances, this operates in sub-millisecond time.
- **Future Enhancement**: On multi-gigabyte Redis production instances with millions of keys, replacing `keys()` with cursor-based `scan()` in chunked batches will eliminate any potential event-loop pauses in Redis.

### 2.3 Adaptive TTLs Based on Query Frequency
- **Current Behavior**: TTLs are static per operation category (300s for unified search, 600s for facets).
- **Future Enhancement**: Highly repetitive hot queries (e.g. popular company directory searches) could receive dynamic TTL extensions, while rapidly mutating job boards could use shorter TTLs.

---

## 3. Explicit Non-Goals for Module 43

The following items are deliberately deferred to subsequent modules according to the canonical roadmap:
1. **Module 44 (Search Security, Privacy, and Data Deletion)**: GDPR "Right to be Forgotten", PII redaction across cached query logs, soft-delete scrubbing, and data retention policies.
2. **Module 45 (Search Performance Tuning and Query Optimization)**: Shard routing optimization, OpenSearch query cache warmup, and segment merging strategies.
3. **Module 46 (Search Analytics, Metrics, and Business Intelligence)**: Aggregation of popular search keywords, zero-result telemetry, and click-through tracking.

