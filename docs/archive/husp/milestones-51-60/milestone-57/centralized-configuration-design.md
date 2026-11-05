# Module 57 — Centralized Configuration Design

## 1. Architectural Model
The centralized configuration model consolidates disparate search parameters into an immutable, versioned runtime snapshot: `SearchCentralizedConfigSnapshot`.

```mermaid
flowchart LR
    UpdateReq[UpdateSearchConfigRequest] --> Validator[SearchConfigurationValidator]
    Validator -->|Valid| Service[SearchConfigurationGovernanceService]
    Validator -->|Invalid| Reject[Rejection: 400 Bad Request]

    Service --> VersionInc[Increment Version v1 -> v2]
    Service --> SnapshotAtomic[AtomicReference.set(newSnapshot)]
    Service --> AuditTrail[Append to Version History List]
    Service --> CacheEvict[Evict Search Caches L1/L2]
```

---

## 2. Key Architectural Invariants
1. **Atomic Snapshot Updates**:
   Configuration is maintained in an `AtomicReference<SearchCentralizedConfigSnapshot>`. Active search queries read an immutable snapshot without thread contention or partial read anomalies.
2. **Fail-Fast Invariant Protection**:
   If validation fails, the `currentSnapshotRef` remains completely untouched. No partial activation occurs.
3. **Automated Cache Invalidation**:
   Whenever a configuration version is activated or rolled back, `SearchCacheService.clearAll()` is automatically executed. This guarantees that stale cached search rankings do not persist across configuration mutations.

