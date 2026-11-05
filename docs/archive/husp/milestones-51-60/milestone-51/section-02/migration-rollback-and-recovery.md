# Module 51 — Migration Rollback and Disaster Recovery (Scope J)

## 1. Overview and Rollback Invariants

Rollback is an emergency operational procedure designed to revert an index cutover immediately if defects, latency spikes, or ranking anomalies occur post-cutover.

### Critical Invariants:
1. **Never Drop Source Indices During Cutover**:
   The source index (`hirrapp_jobs_v1`) is placed in a dormant, read-only state and retained for the duration of the retention window (minimum 72 hours). It is never dropped immediately.
2. **Atomic Rollback**:
   Rollback executes an atomic OpenSearch alias swap reversing `v2` to `v1`.
3. **Immediate Cache Eviction**:
   Rollback purges all search caches to eliminate cached responses generated from `v2`.

---

## 2. Emergency Rollback Workflow

```
[Operator detects anomaly]
        |
        v
POST /api/v1/search/admin/migration/rollback
Payload: { "migrationId": "mig-job-xxx", "reason": "Mapping regression detected" }
        |
        v
OpenSearch Atomic Alias Swap:
  remove alias from hirrapp_jobs_v2
  add alias to hirrapp_jobs_v1
        |
        v
CanonicalIndexRegistry:
  activePhysicalIndex -> hirrapp_jobs_v1
  schemaVersion -> 1
  state -> ACTIVE
        |
        v
Cache Eviction:
  cacheService.clearAll()
        |
        v
Search Traffic Restored to v1 (< 100ms)
```

---

## 3. Post-Rollback Diagnostics & Quarantine

After rollback completes:
- Migration status is marked `ROLLED_BACK`.
- The failed index `hirrapp_jobs_v2` is quarantined and preserved for developer inspection.
- Root Cause Analysis (RCA) is conducted using OpenSearch slow logs and application error traces.
- After fixing the mapping definition or backfill logic, a new migration plan can be generated with target version incremented to `v3`.

