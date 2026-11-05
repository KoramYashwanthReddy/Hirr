# HUSP Module 47 — Authorization and Tenant Quality Review

## 1. Executive Summary

This deliverable evaluates whether HUSP search quality is maintained without bypassing authorization or tenant boundaries. Relevance tests were executed under realistic authenticated contexts (`ROLE_CANDIDATE`, `ROLE_RECRUITER`, `ROLE_ADMIN`, and unauthenticated anonymous).

---

## 2. Role-Aware Search Quality Test Results (Scope I)

Evaluated via `RoleAndTenantQualityVerificationTest`:

| Test ID | Test Scenario | Caller Context | Injected Operation | Expected Result | Observed Result | Status |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **I1** | Candidate Search Boundary | `ROLE_CANDIDATE` | `GET /api/v1/search/candidates?q=Dev` | Strict denial; candidates cannot search peer profiles | HTTP 403 Forbidden returned | **PASS** |
| **I2** | Public Search State Exclusion | Anonymous / Public | `GET /api/v1/search/jobs?q=Project Lead` | Draft/unpublished jobs (`802`) excluded | 802 omitted from results; 200 OK | **PASS** |
| **I3** | Cross-Company Facet Isolation | `ROLE_RECRUITER` (Company 10) | `GET /api/v1/search/facets?companyId=20` | Deny inspection of competitor's facets | HTTP 403 Forbidden (`SearchExceptionHandler`) | **PASS** |
| **I4** | Own Company Facet Access | `ROLE_RECRUITER` (Company 10) | `GET /api/v1/search/facets?companyId=10` | Permit inspection of own company facets | HTTP 200 OK with company facet details | **PASS** |

---

## 3. Security and Tenant Isolation Invariants

### 3.1 Server-Side Context Enforcement
* Search authorization never trusts client-supplied tenant headers or query parameters without validating the authenticated JWT principal.
* If a caller with `companyId=10` passes `companyId=20` in the request parameters, `SearchAuthorizationService.assertFacetAccess` detects the mismatch and immediately throws `AccessDeniedException`.

### 3.2 Metadata and Facet Aggregation Non-Leakage
* Facet aggregation queries execute strictly within the authorized filter boundary.
* Unauthenticated callers querying facets do not receive counts or attribute distributions derived from unapproved, draft, or cross-tenant private records.

### 3.3 Anti-Contamination in Cache
* Cache keys constructed by `SearchCacheKeyBuilder` incorporate `tenantId` and `authTier` (`prefix:op:tenantId:authTier:...`).
* A cached facet response generated for an authenticated Recruiter can never be served to an anonymous or candidate caller.

