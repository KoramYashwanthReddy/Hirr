# Module 51 — Cutover Strategy (Scope E)

## 1. Zero-Downtime Atomic Alias Cutover

Zero-downtime cutover is achieved by switching OpenSearch aliases atomically using OpenSearch's `_aliases` API:

```json
POST /_aliases
{
  "actions": [
    { "remove": { "index": "hirrapp_jobs_v1", "alias": "hirrapp_jobs_read" } },
    { "add":    { "index": "hirrapp_jobs_v2", "alias": "hirrapp_jobs_read" } },
    { "remove": { "index": "hirrapp_jobs_v1", "alias": "hirrapp_jobs_write" } },
    { "add":    { "index": "hirrapp_jobs_v2", "alias": "hirrapp_jobs_write" } }
  ]
}
```

### Key Properties:
- **Instantaneous**: The alias mutation is executed within a single cluster state update transaction.
- **Zero Gap**: Queries executing during the cutover either read from `v1` or `v2`. At no point is the alias missing or unmapped.
- **No HTTP 5xx Errors**: Callers never experience connection drops, missing index errors, or query rejections.

---

## 2. Pre-Cutover Verification Gate

Cutover is not permitted until source-to-index consistency verification has passed:
- `plan.isConsistencyVerified()` must be `true`.
- `plan.getStatus()` must be `SearchIndexMigrationStatus.VERIFIED`.
- Attempting to call `executeCutover` on an unverified migration throws an `IllegalStateException` with code `PRE-CUTOVER GATE REJECTION`.

---

## 3. Post-Cutover Actions

Upon successful alias update:
1. **Canonical Registry Update**:
   - `CanonicalIndexRegistry.updateActiveIndex(family, targetPhysicalIndex, targetVersion, message)` is invoked.
   - Active physical index pointer in memory points to `hirrapp_jobs_v2`.
   - `IndexLifecycleState` transitions to `ACTIVE`.
2. **Dual-Tier Cache Eviction**:
   - `SearchCacheService.clearAll()` flushes Redis L2 search keys and local Caffeine L1 entries so stale results mapped to older schemas are discarded.
3. **Source Index Preservation**:
   - `hirrapp_jobs_v1` is **NOT** dropped. It is placed into dormant/retired state for the duration of the rollback retention window (minimum 72 hours).

