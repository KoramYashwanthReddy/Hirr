# WS1 Tenant Isolation Verification

**Scope:** source-backed reachability review of `TenantDataIsolationGuard` and its production callers. This is not a full route-by-route tenant authorization certification.

## Finding

**No currently reachable exploit was confirmed. The guard abstraction is fail-open for missing ownership/context, but its only production integration is `CacheAsideService`, and repository search found no production call sites of that service.** This supports a latent security design risk, not a claim that a public endpoint currently leaks cross-tenant data.

## Guard behavior

`src/main/java/com/hyrrapp/common/tenant/TenantDataIsolationGuard.java`, `assertBelongsToTenant`, returns when `resourceCompanyId` is null. It also only rejects a tenant mismatch when `currentTenantId` is non-null. Global admins bypass the comparison. Thus a non-global caller with no current tenant is permitted by this helper, as is any caller that supplies no owner ID.

`CacheAsideService` (`src/main/java/com/hyrrapp/config/redis/CacheAsideService.java`) accepts an optional guard dependency and calls it on cache hits and database results only when both the guard and `resourceCompanyId` are non-null. `getOrLoad` delegates with null ownership fields, which may represent shared/global data. A guard rejection on a cache hit is caught by the broad Redis fallback handler; the database loader then runs, and the second guard check is outside that handler. With a supplied non-null owner this still denies a mismatched tenant, though the denial is logged as a Redis GET failure.

## Production caller matrix

| Caller / classification | Resource type | Tenant source | Null tenant behavior | Null resource-company behavior | Additional authorization | Evidence |
|---|---|---|---|---|---|---|
| `CacheAsideService.getOrLoad` — **INTENTIONALLY PUBLIC/GLOBAL only by contract; currently unused** | Caller-defined cache item. | None supplied. | No context requirement. | It passes null owner and skips guard. Method contract does not enforce that data is actually global. | No method-level authorization. Any future tenant-owned use is **POTENTIALLY VULNERABLE** until contract is tightened. | `CacheAsideService`; no production call sites found. |
| `CacheAsideService.getOrLoadWithTenantGuard` — **POTENTIALLY VULNERABLE abstraction; currently unreachable from production call sites** | Caller-defined tenant resource. | Caller supplies owner; guard reads `TenantContextHolder.getTenantId()`. | Non-global caller with null context is allowed by guard. | Caller only invokes guard when owner is non-null, so null skips it. | No authorization beyond guard. For non-null owner + non-null mismatched context it rejects. | `CacheAsideService`, `TenantDataIsolationGuard`; call-site search. |
| `CacheAsideService.getOrLoadProtected` — **UNVERIFIED for tenant-owned use** | Caller-defined cache item. | Generation supplier only. | No tenant check. | No tenant owner parameter. | Must not be used for tenant-owned data without an independent authorization layer. | `CacheAsideService`; no production call sites found. |
| Direct guard call — **no production caller found** | N/A | N/A | N/A | N/A | Tests directly cover matching and mismatched non-null tenant cases. | Production Java search for `assertBelongsToTenant`. |
| Application submission — **CONFIRMED SAFE for candidate identity and resume ownership; intentionally cross-company** | Published job/application. | Candidate user from authenticated principal; company ID read from persisted job. Tenant context may be absent for candidate without company membership. | No guard dependency; normal candidate workflow continues. | Job company ID is read from persisted `JobPosting`; request does not provide it. | `/api/applications/**` requires authentication; resume is looked up by both document ID and candidate user ID; job status/deadline checked. | `SecurityConfig`, `JobApplicationController`, `JobApplicationServiceImpl`. This does not prove authorization of every application API route. |

The labels are scoped to the inspected paths. **No path was classified CONFIRMED VULNERABLE** because no production call chain to the unsafe cache abstraction was found; the helper itself remains potentially vulnerable for future tenant-owned callers.

These results are repository-wide lexical call-site evidence, not runtime traffic or reflection/bean-expression proof. Tests exercise the guard/cache classes directly; they do not establish a production route.

## Tenant context and workflow boundary

`TenantContextFilter` resolves authenticated user membership through `TenantAuthorizationService`, sets the context only for a descriptor containing a tenant ID, and clears both tenant context and MDC in its downstream `finally`. Some non-strict paths can continue without a resolved tenant; this is consistent with candidate-facing operations that do not act on behalf of a company. Security configuration requires authentication for `/api/applications/**`.

`TenantContextHolder.setContext` writes both its descriptor ThreadLocal and `InternalTenantContext`; `clear` removes both. The filter's `shouldNotFilter` excludes OPTIONS and selected static paths, while ordinary filtered requests clear in `finally`. The filter's strict company/recruiter paths return 403 on tenant resolution errors; other authenticated paths can proceed without tenant context. The repository has many scheduled/background components, so this focused review does not certify all workers. `EnterpriseEventBus` saves/restores or clears tenant context around dispatch, and `DefaultSagaCoordinator` sets/clears context around saga execution. `MdcTaskDecorator` propagates MDC observability values and is not evidence of tenant-context propagation. Per-worker isolation and exceptional cleanup outside those inspected paths remain **unverified**.

One cleanup edge deserves follow-up: the strict-path 403 return occurs before the filter's downstream `try/finally`. In the shown control flow, tenant resolution throws before this invocation calls `setContext`, and normal prior filtered requests clear in their own `finally`; however, the branch itself does not clear a context that some earlier component may already have placed on that thread. No reproducible leak was established, but this is not proof of the class-level “zero ThreadLocal leakage” comment for all entry conditions.

The reviewed `POST /api/applications/jobs/{jobId}/apply` path derives candidate identity from `UserPrincipal` and obtains company ownership from the persisted job. It does not call `TenantDataIsolationGuard`; the authorization policy is candidate access to an eligible published job, not membership in the hiring company. This confirms the guard is not the authorization mechanism for this workflow.

## Test evidence and limits

- `TenantContextAndCrossServiceAuthorizationTest` covers a matching tenant and a non-null cross-tenant mismatch; it does not cover null owner or missing tenant behavior.
- `RedisCacheArchitectureAndConsistencyTest` covers cross-tenant cache access with non-null owner and non-null tenant context; it does not cover fail-open null cases.
- `JobApplicationLifecycleIntegrationTest` covers service-level application validation, including foreign resume rejection. The reviewed submission tests do not exercise an authenticated HTTP request or tenant-filter boundary.
- No focused test was found for `TenantContextFilter` stale context across excluded OPTIONS/static paths or for tenant propagation/isolation in every scheduled and asynchronous worker.
- No tests were run for this documentation-only review.

## Security disposition

**Severity:** latent/conditional medium design risk; no confirmed reachable production vulnerability from the inspected call graph. Confidence is high for the guard and lexical caller behavior, limited to this working tree and not production runtime configuration.

Before a new production caller uses the cache helper for company-owned data, define distinct shared-data and tenant-owned access modes, require an authenticated tenant for tenant-owned records, and test null owner/context, global admin, cache hit, and database miss. Do not infer that a null owner is safe for arbitrary tenant records. This review does not make that contract choice or apply a speculative guard change.
