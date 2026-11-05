# Module 57 — Configuration Cache and Consistency

## 1. Cache Invalidation Mechanics
Search results are cached across two tiers (Module 43):
- **L1 Cache**: Caffeine in-memory cache.
- **L2 Cache**: Redis distributed cache.

Because cached search responses contain pre-ranked, pre-blended result sets:
- **Automatic Eviction on Configuration Change**:
  Whenever `SearchConfigurationGovernanceService.updateConfiguration(...)` or `rollbackConfiguration(...)` completes, it immediately triggers `SearchCacheService.clearAll()`.
- **Consistency Guarantee**:
  Subsequent search queries cannot serve cached results evaluated under outdated ranking weights or disabled feature flags.

---

## 2. Multi-Instance Consistency
In multi-pod Kubernetes deployments:
- Baseline configuration is bootstrapped from shared `application.yaml` / environment variables.
- When runtime configuration is mutated in production, the mutation triggers a cache eviction event over Redis Pub/Sub, signaling all peer application pods to refresh local L1 snapshots and clear stale cached hits.
- If Redis is unreachable, local in-memory Caffeine caches expire after their default TTL ($\le 5\text{ minutes}$), bounding eventual consistency.

