# HirrApp Unified Search Platform (HUSP) — Module 40 Tenant Isolation Review
## Verification of Multi-Tenant Security, Query Scoping, and Cross-Tenant Data Leakage Prevention for Company Administrators and Owners

### 1. Executive Summary

Enterprise recruitment platforms must ensure absolute tenant data isolation. Company Administrators and Company Owners manage their organization's talent pipelines, internal documents, and job requisitions. Under no circumstances should an administrator or owner of Company A be capable of discovering, viewing, or aggregating candidates' private evaluations, internal requisitions, or recruitment documents belonging to Company B.

---

### 2. Tenant Isolation Enforcement Vectors

#### 2.1 Server-Derived Tenant Context
- In `DefaultSearchAuthorizationService.java`:
  - The effective tenant ID is derived exclusively from the authenticated JWT principal (`principal.getCompanyId()`).
  - Client-supplied `tenantId` parameters in HTTP query strings or request bodies are strictly validated against `principal.getCompanyId()`.
  - If a non-platform-admin client attempts to query another tenant's data or pass a mismatched `tenantId`, `resolveEffectiveTenantId` immediately throws:
    `AccessDeniedException("Access denied: client-supplied tenantId cannot override authenticated server-side tenant context")`.

#### 2.2 Server-Side Query Rewriting & OpenSearch Term Filtering
- In `DefaultSearchQueryPlanner.java`:
  - When querying tenant-isolated domains (`DOCUMENT`, `RECRUITMENT_CONTENT`, or company-scoped requisitions), the query planner enforces `mandatoryTenantFilterRequired(domain)`.
  - The engine injects mandatory filter clauses:
    ```json
    {
      "term": { "tenantId": 10 }
    }
    ```
  - This ensures that OpenSearch never retrieves index records outside the requester's tenant boundary, regardless of user query string or wildcard inputs.

#### 2.3 Facet Intelligence Shielding
- Competitor organizations must not deduce peer hiring trends, salary distributions, or departmental growth.
- `assertFacetAccess(requestedCompanyId, principal)` strictly rejects cross-company facet requests with HTTP 403 unless the caller is a global platform administrator (`ROLE_ADMIN`).

#### 2.4 Interviewer Isolation Boundary
- Interviewers (`ROLE_INTERVIEWER`) have no tenant-wide document or candidate search rights.
- Their access to candidate information is strictly scoped to interviews where `principal.getUserId()` is an assigned participant (`findInterviewsForInterviewer`).

---

### 3. Automated Security Verification

The tenant isolation invariants were verified across the following test suites:
1. `TenantIsolationValidatorTest`: 4 test cases confirming that multi-tenant search requests strictly enforce company boundaries.
2. `SearchAuthorizationIntegrationTest.testTenantSpoofingRejected`: Confirms HTTP 403 when a user from company 10 attempts to query `tenantId=999`.
3. `SearchAuthorizationIntegrationTest.testCompanyFacetsCrossTenantRejected`: Confirms HTTP 403 when inspecting facets for a different company.

