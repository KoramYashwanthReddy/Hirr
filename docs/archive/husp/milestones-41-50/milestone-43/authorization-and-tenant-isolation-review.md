# HUSP Module 43 — Authorization and Tenant Isolation Review

## 1. Security Architecture & Threat Model

In multi-tenant search systems, caching introduces potential security vulnerabilities if not guarded with defense-in-depth controls:
- **Cross-Tenant Information Leakage**: Tenant A executes a sensitive search; the cached results are improperly returned to Tenant B who runs the same keywords.
- **Privilege Escalation**: A recruiter searches candidate profiles with salary requirements; an unauthenticated or general user runs the same query and receives the cached recruiter response.
- **Stale Access Control**: A user's permissions are revoked, but cached responses continue to be returned without re-evaluating access policies.

Module 43 neutralizes these threats through a three-layer verification model:

```
[Request Arrives]
      |
      v
+-------------------------------------------------------+
| LAYER 1: Pre-Read Authorization Evaluation           |
| - UnifiedSearchRequestValidator.validate(...)        |
| - SearchAuthorizationService.assertFacetAccess(...)  |
| - Unauthenticated / Unauthorized -> HTTP 401 / 403   |
+-------------------------------------------------------+
      | (Passed)
      v
+-------------------------------------------------------+
| LAYER 2: Tenant-Partitioned Key Encoding              |
| - SearchCacheKeyBuilder:                              |
|   Encodes exact tenant scope (e.g. t10 vs t20)        |
|   Encodes caller auth tier (PUBLIC / USER / RECRUITER)|
|   Keys for different tenants NEVER overlap            |
+-------------------------------------------------------+
      | (Lookup in Cache)
      v
+-------------------------------------------------------+
| LAYER 3: Post-Deserialization Boundary Check          |
| - DualTierSearchCacheManager.deserializeAndValidate   |
| - Compares cached envelope tenantId against caller    |
| - Checks cached authTier against caller role          |
| - Discrepancy -> Evicts and treats as cache miss      |
+-------------------------------------------------------+
      | (Validated)
      v
[Serve Response]
```

---

## 2. Review of Critical Security Enforcements

### 2.1 Pre-Read Authorization Guarantee
Cache lookup is placed downstream of Spring Security filter chains and request validation. For instance, in `GlobalSearchController`:
```java
@GetMapping("/facets")
public ResponseEntity<ApiResponse<FacetResponse>> getFacets(
        @RequestParam(required = false, name = "companyId") Long companyId,
        @AuthenticationPrincipal SearchPrincipal principal
) {
    if (companyId != null) {
        searchAuthorizationService.assertFacetAccess(companyId, principal);
    }
    // Cache lookup ONLY executes if assertFacetAccess succeeds
    ...
```
If caller `principal` is from Company 20 and requests facets for `companyId=10`, `assertFacetAccess` throws `AccessDeniedException` (HTTP 403) before the cache is queried.

### 2.2 Post-Deserialization Tenant Validation
Even if a key collision were maliciously engineered or corrupted, the deserialized `SearchCacheEnvelope` contains the authoritative `tenantId`:
```java
if (!isPlatformAdmin && envelope.getTenantId() != null) {
    if (expectedTenantId == null || !expectedTenantId.equals(envelope.getTenantId())) {
        log.warn("Security boundary violation detected in cache read: expectedTenant={} but cachedTenant={}. Rejecting cache hit.",
                expectedTenantId, envelope.getTenantId());
        return Optional.empty();
    }
}
```

### 2.3 Role Elevation Prevention
If an envelope was cached under the `RECRUITER` tier, it is guarded against general users:
```java
String cachedAuthTier = envelope.getAuthTier();
if ("RECRUITER".equals(cachedAuthTier) || "ADMIN".equals(cachedAuthTier)) {
    if (expectedAuthTier == null || (!"RECRUITER".equals(expectedAuthTier) && !"ADMIN".equals(expectedAuthTier))) {
        log.warn("Privilege escalation detected in cache read: cachedAuthTier={} but callerAuthTier={}. Rejecting cache hit.",
                cachedAuthTier, expectedAuthTier);
        return Optional.empty();
    }
}
```

---

## 3. Verification Evidence

The security controls were verified through automated tests in `DualTierSearchCacheManagerTest` and `SearchCacheIntegrationTest`:
1. **`testTenantBoundaryEnforcement`**: Verified that an envelope stored under Tenant 10 returns `Optional.empty()` when queried with Tenant 20 credentials.
2. **`testAuthTierElevationGuard`**: Verified that a candidate search cached by a recruiter returns `Optional.empty()` when queried by a standard user.
3. **`testTenantCacheIsolation`**: Verified that identical search queries executed by Recruiter 10 and Recruiter 20 produce distinct cache entries with zero cross-tenant hits.
4. **`testAdminCacheEndpoints`**: Verified that unauthenticated users and non-admin roles receive HTTP 403 Forbidden when attempting to access cache management endpoints.

