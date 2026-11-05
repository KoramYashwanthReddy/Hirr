# Module 30 — Runtime Consistency, Thread Safety, and Atomic Updates

## 1. Executive Summary
This document specifies the concurrency model, atomic state management, and thread-safety guarantees implemented in `SearchRankingConfigurationServiceImpl`.

## 2. Concurrency Model and Non-Blocking Reads

HUSP handles concurrent search queries across multi-threaded workers. The configuration service must support high read throughput with zero locking contention during search execution.

### 2.1 Atomic Snapshot Architecture
```
                           +----------------------------------------+
                           | SearchRankingConfigurationServiceImpl  |
                           +----------------------------------------+
                                               |
                                     (AtomicReference)
                                               |
                                               v
                          +------------------------------------------+
                          |      RankingConfigurationSnapshotDto     |
                          |  - Immutable value object                |
                          |  - version: 1                            |
                          |  - enabled: true                         |
                          |  - featureFlags: Map<String, Boolean>    |
                          |  - weights: Immutable Config DTOs        |
                          +------------------------------------------+
```

1. **Immutable Snapshot**: `RankingConfigurationSnapshotDto` is an immutable data structure.
2. **Lock-Free Reads**: During search query execution, worker threads read the active snapshot via `snapshotRef.get()` in `O(1)` time without acquiring any mutex, synchronization, or lock.
3. **Atomic Swap**: Updates are applied using copy-on-write semantics. When an administrative mutation occurs:
   - The command is thoroughly validated against all business invariants.
   - If validation fails, an exception is thrown, an audit record is logged with status `REJECTED`, and the active snapshot remains untouched.
   - If validation passes, a new immutable snapshot is constructed with incremented version counter and timestamp.
   - The reference is swapped atomically (`snapshotRef.set(updatedSnapshot)`).
   - In-flight search queries continue reading their existing snapshot instance; subsequent queries immediately observe the new snapshot.

## 3. Invariant Protection and Rejection Semantics

The configuration service acts as an impermeable firewall protecting the search platform from invalid configuration states.

### 3.1 Non-Negotiable Invariants
- **Preserve Explicit Sort Order**: Explicit sort orders chosen by users (`date_desc`, `salary_desc`, `title_asc`) must never be overridden by relevance ranking. Any update payload containing `preserveExplicitSortOrder = false` is rejected with `RankingConfigurationValidationException`.
- **Finite Score Bounding**: `maxBoundedScore` must be a finite positive number within `[1.0, 1,000,000.0]`. `Double.NaN`, `Double.POSITIVE_INFINITY`, and negative values are strictly rejected.
- **Cross-Domain Bounds**: `maxConsecutivePerDomain` is enforced within `[1, 10]`, `maxConsecutivePerOrganization` within `[1, 5]`, and `maxLookaheadWindow` within `[2, 20]`.
- **Valid Feature Flag Keys**: Unknown or arbitrary flag keys are rejected to prevent polluting the configuration state.

### 3.2 Atomicity Guarantee
If an update command contains 5 valid properties and 1 invalid property (e.g. `primarySkillMatchWeight = -1.0`), the entire update transaction is rejected. No partial update is applied.

