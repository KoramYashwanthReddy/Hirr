# Multi-Tenant Security and Isolation Audit

## 1. Multi-Tenant Architecture & Invariants
HirrApp operates on a multi-tenant enterprise recruitment architecture where recruiters and hiring managers belonging to Company A must never observe, search, aggregate, or infer data belonging to Company B.

### Invariant 1: Server-Side Tenant Derivation
* The tenant context is derived **strictly** from the authenticated `SearchPrincipal.companyId`.
* Query parameters or payload attributes such as `?tenantId=123` or `?companyId=123` provided by clients are cross-checked against `principal.getCompanyId()`.
* If a non-platform-admin client submits a mismatching `clientRequestedTenantId`, `DefaultSearchAuthorizationService.resolveEffectiveTenantId` immediately logs a security violation and throws `AccessDeniedException`.

### Invariant 2: Tenant Routing & Filter Isolation
* OpenSearch queries for tenant-isolated domains (e.g., recruitment documents) inject hard filters:
  ```json
  { "term": { "companyId": <trusted_tenant_id> } }
  ```
* Any user attempting to pass a conflicting `companyId` filter inside `filterMap` is blocked by `validateTenantFilterBoundaries`.

### Invariant 3: Aggregation & Facet Shielding
* Competitive intelligence could be extracted if a tenant were able to request facet distributions for another company (e.g., salary bands, diversity counts, application volumes).
* `assertFacetAccess(requestedCompanyId, principal)` verifies that if a specific company's facets are requested, the caller's company matches or the caller is a verified platform administrator.

### Invariant 4: Cache Namespace Partitioning
* Cache keys in Redis explicitly namespace tenant identifiers: `husp:search:t_{tenantId}:r_{roleCategory}:{queryHash}`.
* Cross-tenant cache pollution or cache data leaks are impossible due to key separation.

## 2. Multi-Tenant Verification Results
| Verification Item | Tested Scenario | Expected Result | Actual Result |
| :--- | :--- | :--- | :--- |
| **Tenant Override Attack** | Recruiter (Company 50) sends `tenantId=999` | Throws `AccessDeniedException` | PASS (`TC-58-03`) |
| **Facet Bleed Attack** | Recruiter (Company 100) requests facets for Company 200 | Throws `AccessDeniedException` | PASS (`TC-58-04`) |
| **Document Filter Tamper** | Recruiter (Company 20) adds `companyId=999` to document filters | Throws `AccessDeniedException` | PASS (`TC-58-05`) |
| **Cache Key Segregation** | Identical query executed by Company 101 and Company 102 | Separate keys, isolated data | PASS (`TC-58-09`) |

