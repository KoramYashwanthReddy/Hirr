# HirrApp Unified Search Platform (HUSP) — Module 42
## Security Defects, Verification Findings, and Remediations

### 1. Executive Summary
During the comprehensive Module 42 audit of cross-role search permissions and tenant isolation, several architectural nuances and edge-case behaviors were identified, analyzed, and verified. No exploitable cross-tenant vulnerabilities or privilege escalations were discovered in the existing codebase.

This document details the boundary conditions tested, findings, and safeguards validated during Module 42.

---

### 2. Verified Vulnerability Classes and Edge Cases

#### 2.1 Issue 1: Filter Operator Normalization in Tenant Boundaries
* **Classification**: Input Validation & Filter Normalization
* **Location**: `UnifiedSearchRequestValidator.java`
* **Finding**: `SearchFilterOperator.fromString` requires standard canonical codes (`EQ`, `IN`, `GTE`, `LTE`). If a client attempts to pass `"EQUALS"` or arbitrary SQL-style operator strings, validation rejects it with HTTP 400 Bad Request before filter execution.
* **Resolution/Verification**: Documented and verified that both malformed operator strings (HTTP 400) and cross-tenant `companyId` injections with valid operators (HTTP 403 Forbidden) fail closed, preventing filter-based bypasses.

#### 2.2 Issue 2: Tenant Context Requirement on Multi-Domain Requests Containing `DOCUMENT`
* **Classification**: Multi-Domain Query Planning Safeguard
* **Location**: `DefaultSearchQueryPlanner.java` (lines 266-270)
* **Finding**: When an unauthenticated caller or platform administrator requests domain `DOCUMENT` without supplying a `tenantId`, `DefaultSearchQueryPlanner` throws:
  `AccessDeniedException: Access denied: tenant context is required for tenant-isolated domain 'document'`
* **Analysis**: This is a deliberate defense-in-depth invariant: `DOCUMENT` is strictly tenant-isolated. Even a platform superadmin cannot run an un-scoped cross-tenant document search without designating a tenant context.
* **Verification**: Verified via `testPlatformAdminAllDomainsAllowed` and `AnonymousPersonaTests.testDocumentDomainForbidden`.

#### 2.3 Issue 3: Facet Aggregation Cross-Tenant Probing Defense
* **Classification**: Metadata Reconnaissance Prevention
* **Location**: `DefaultSearchAuthorizationService.assertFacetAccess`
* **Finding**: Probing competing tenants' salary and organizational distributions via `GET /api/v1/search/facets?companyId=XYZ` could leak competitive recruitment intelligence.
* **Verification**: Confirmed that unless the caller possesses `ROLE_ADMIN`, `ROLE_SUPERADMIN`, or matches `principal.companyId == XYZ`, the request throws `AccessDeniedException` (HTTP 403).

#### 2.4 Issue 4: Typeahead Suggestion Talent Pool Shielding
* **Classification**: Cross-Domain Information Leakage
* **Location**: `SearchAutocompleteEngine.java` (lines 211-233)
* **Finding**: Unauthenticated callers querying typeahead without specifying a domain must not receive candidate or internal document suggestions.
* **Verification**: Verified that `SearchAutocompleteEngine.resolveTargetDomains` omits `CANDIDATE` and `DOCUMENT` from target domains for unprivileged callers, restricting suggestions to `JOB` and `COMPANY`.

---

### 3. Remediation Matrix

| Defect / Edge Case ID | Component | Risk Level | Status | Test Verification Method |
| :--- | :--- | :--- | :--- | :--- |
| **SEC-M42-01** | `DefaultSearchAuthorizationService` | Critical | Verified | `CrossRoleSearchAuthorizationIntegrationTest.testTenantSpoofingRejected` |
| **SEC-M42-02** | `DefaultSearchAuthorizationService` | Critical | Verified | `CrossRoleSearchAuthorizationIntegrationTest.testUnauthenticatedTenantSpecificationRejected` |
| **SEC-M42-03** | `UnifiedSearchRequestValidator` | High | Verified | `CrossRoleSearchAuthorizationIntegrationTest.testCrossTenantDocumentFilterRejected` |
| **SEC-M42-04** | `DefaultSearchAuthorizationService` | High | Verified | `CrossRoleSearchAuthorizationIntegrationTest.testCrossCompanyFacetInspectionRejected` |
| **SEC-M42-05** | `SearchAutocompleteEngine` | Medium | Verified | `CrossRoleSearchAuthorizationIntegrationTest.testAutocompleteCandidateForbidden` |
| **SEC-M42-06** | `DefaultSearchAuthorizationService` | Medium | Verified | `CrossRoleSearchAuthorizationIntegrationTest.SnippetSanitizationTests` |

