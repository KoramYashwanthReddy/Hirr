# Module 57 — Configuration Activation, Reload, and Rollback

## 1. Atomic Hot-Reload Semantics
HUSP supports runtime hot-reload of search behavioral configuration without requiring JVM restarts:
- **Lock-Free Reads**: Search query planning and ranking code access `governanceService.getActiveSnapshot()`, which returns the current reference via `AtomicReference`. This requires zero locks or thread synchronization.
- **Atomic Pointer Swap**: When an update or rollback is activated, `currentSnapshotRef.set(newSnapshot)` swaps the reference instantaneously. Active queries executing on the previous snapshot complete cleanly; subsequent queries immediately observe the new configuration.

---

## 2. Reversible Rollback Protocol
If an activated configuration induces unexpected latency or elevated error rates:
1. Administrator calls `POST /api/v1/search/admin/configuration/rollback/{targetVersion}`.
2. The service locates the target version in `versionHistory`.
3. A new version is generated with the parameters of the target version and activated atomically.
4. L1 and L2 caches are cleared immediately via `SearchCacheService.clearAll()`.
5. Service health and SLO compliance are verified in `/api/v1/search/admin/reliability/assessment`.

