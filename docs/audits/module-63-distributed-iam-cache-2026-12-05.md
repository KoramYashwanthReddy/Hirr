# Module 63 distributed IAM cache implementation review

Date: 2026-12-05. Status: **in progress**.

## Implemented in this pass

- Hardened the existing `EnforcementCacheService` authoritative decision cache. Keys now contain the complete eleven-field security revision vector instead of its sum. Cached ALLOW reads require an exact revision-vector match, a complete authoritative allow, a future expiry, the expected tenant and principal, and the expected policy revision. Missing current revisions cause a cache miss, so the policy decision point follows its authoritative evaluation path. Previously stored sum-based keys become misses under the new key shape.
- Hardened the existing generic distributed cache manager. A tenant-isolated policy with no tenant context now bypasses Redis and loads from the caller's authoritative source. Versioned reads reject unversioned, incompatible, or stale entries; a negative-cache sentinel cannot satisfy a versioned read. Coalesced loads are separated by expected generation. Its health result now uses `CacheService.isAvailable()` instead of a logically always-true existence expression. Targeted eviction rejects patterns outside the selected namespace and reports failure when Redis is unavailable.
- Replaced the System Admin cache page's synthetic cluster metrics and arbitrary prefix form with the existing distributed cache APIs: `GET /api/v1/admin/cache/distributed/metrics`, `/policies`, `/invalidations/recent`, and `POST /evict`. The page shows recorded in-process metrics, registered policy namespaces, recent invalidations, and a company-scoped eviction form requiring a reason. It does not claim to show Redis memory, key count, client count, Redis version, or uptime, which these APIs do not supply.

## Existing infrastructure and limits

The repository already has Redis configuration, a cache manager, policy registry, invalidation event table and APIs, the canonical enforcement decision cache, transactional cache invalidation, and related tests. This pass reuses those components. No database migration or new Redis activation setting was introduced.

The full Module 63 objective remains open: complete IAM data caching and lifecycle coverage, integration of all identity/role/permission/assignment/policy mutations, durable cross-instance revision coordination, reliable failed-invalidation recovery, cache reconciliation and warm-up, complete operational reporting, and company governance UI. The distributed cache metrics are process-local counters, not cluster-wide measurements. `deletePattern` has no success result, so a successful Redis health check before eviction cannot prove every key was deleted. Module 61 and 62 integration remains incomplete.

## Verification

`.\mvnw.cmd test '-Dtest=EnforcementCacheRevisionIsolationTest,Module37DistributedCacheStrategyTest,DistributedAsyncWebSocketSearchExportSecurityTest' '-Dlogging.level.root=ERROR'` passed 31/31 tests. After the final tenant-pattern validation edit, `.\mvnw.cmd test '-Dtest=Module37DistributedCacheStrategyTest' '-Dlogging.level.root=ERROR'` passed 24/24 tests. `npm.cmd --prefix frontend run build` passed after the final UI edit. `node --test frontend/tests/admin-roles-react-experience.test.mjs` passed 5/7 checks and failed two existing architecture checks: `iam-admin.api.ts` has 173 lines and company role React pages conflict with the test's old folder rule. `docker info --format '{{.ServerVersion}}'` failed outside the sandbox because the Docker Desktop Linux engine pipe is absent, so isolated Redis and PostgreSQL integration tests could not run. Browser end-to-end verification was not run.
