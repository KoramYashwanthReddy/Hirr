# HirrApp Unified Search Platform (HUSP) — Module 42
## Canonical Acceptance Report (AC-01 through AC-25)

### Module 42: Cross-Role Search Permissions and Tenant Isolation Verification

| Criterion ID | Requirement Statement | Verification Status | Verification Evidence / Test Mapping |
| :--- | :--- | :--- | :--- |
| **AC-01** | Anonymous users can query public `JOB` and `COMPANY` search domains. | **VERIFIED** | `CrossRoleSearchAuthorizationIntegrationTest.testPublicDomainsAllowed` (HTTP 200) |
| **AC-02** | Anonymous users are blocked with 403 when requesting `CANDIDATE` domain. | **VERIFIED** | `CrossRoleSearchAuthorizationIntegrationTest.testCandidateDomainForbidden` (HTTP 403) |
| **AC-03** | Anonymous users are blocked with 403 when requesting `DOCUMENT` domain. | **VERIFIED** | `CrossRoleSearchAuthorizationIntegrationTest.testDocumentDomainForbidden` (HTTP 403) |
| **AC-04** | Anonymous callers are blocked from candidate domain search endpoint `/api/v1/search/candidates`. | **VERIFIED** | `CrossRoleSearchAuthorizationIntegrationTest.testGetCandidatesEndpointForbidden` (HTTP 403) |
| **AC-05** | General users (`ROLE_USER`/`ROLE_CANDIDATE`) can query `JOB` and `COMPANY` domains. | **VERIFIED** | `CandidateGeneralUserPersonaTests.testPublicSearchAllowed` (HTTP 200) |
| **AC-06** | General users are blocked with 403 when requesting `CANDIDATE` or `DOCUMENT` domains. | **VERIFIED** | `CandidateGeneralUserPersonaTests.testCandidateSearchForbidden`, `testDocumentSearchForbidden` |
| **AC-07** | Interviewers (`ROLE_INTERVIEWER`) can query `JOB` and `COMPANY` domains. | **VERIFIED** | `InterviewerPersonaTests.testPublicSearchAllowed` (HTTP 200) |
| **AC-08** | Interviewers are strictly blocked with 403 when requesting `CANDIDATE` or `DOCUMENT` domains. | **VERIFIED** | `InterviewerPersonaTests.testCandidateSearchForbidden`, `testDocumentSearchForbidden` |
| **AC-09** | Recruiters (`ROLE_RECRUITER`) can search `CANDIDATE` talent pool and internal `DOCUMENT` domain. | **VERIFIED** | `RecruiterAndHiringManagerPersonaTests.testRecruiterCandidateSearchAllowed`, `testRecruiterDocumentSearchAllowed` |
| **AC-10** | Hiring Managers (`ROLE_HIRING_MANAGER`) can search `CANDIDATE` talent pool. | **VERIFIED** | `RecruiterAndHiringManagerPersonaTests.testHiringManagerCandidateSearchAllowed` (HTTP 200) |
| **AC-11** | Company Administrators (`ROLE_COMPANY_ADMIN`) can search `CANDIDATE` and `DOCUMENT` domains. | **VERIFIED** | `CompanyAdminAndOwnerPersonaTests.testCompanyAdminCandidateSearchAllowed`, `testCompanyAdminDocumentSearchAllowed` |
| **AC-12** | Company Owners (`ROLE_COMPANY_OWNER`) can search `CANDIDATE` domain. | **VERIFIED** | `CompanyAdminAndOwnerPersonaTests.testCompanyOwnerCandidateSearchAllowed` (HTTP 200) |
| **AC-13** | Platform Administrators (`ROLE_ADMIN`, `ROLE_SUPERADMIN`) can search all domains. | **VERIFIED** | `PlatformAdminPersonaTests.testPlatformAdminAllDomainsAllowed` (HTTP 200) |
| **AC-14** | Client-supplied `tenantId` cannot override authenticated user's server-side `companyId`. | **VERIFIED** | `MultiTenantIsolationAttackTests.testTenantSpoofingRejected` (HTTP 403) |
| **AC-15** | Unauthenticated requests supplying `tenantId` fail closed with HTTP 403. | **VERIFIED** | `MultiTenantIsolationAttackTests.testUnauthenticatedTenantSpecificationRejected` (HTTP 403) |
| **AC-16** | Cross-tenant document filter injection (`companyId != principal.companyId`) fails closed with 403. | **VERIFIED** | `MultiTenantIsolationAttackTests.testCrossTenantDocumentFilterRejected` (HTTP 403) |
| **AC-17** | Global facet aggregation without `companyId` is accessible publicly. | **VERIFIED** | `AnonymousPersonaTests.testAutocompleteJobAllowed`, `SearchAuthorizationIntegrationTest.testGlobalFacetsPublic` |
| **AC-18** | Company-specific facet inspection requires matching company membership or platform admin. | **VERIFIED** | `MultiTenantIsolationAttackTests.testCrossCompanyFacetInspectionRejected`, `PlatformAdminPersonaTests.testPlatformAdminCrossTenantFacetsAllowed` |
| **AC-19** | Autocomplete with `domain=candidate` fails closed with 403 for unprivileged callers. | **VERIFIED** | `AnonymousPersonaTests.testAutocompleteCandidateForbidden`, `CandidateGeneralUserPersonaTests.testAutocompleteCandidateForbidden` |
| **AC-20** | Cross-domain autocomplete for unprivileged callers filters out candidate and document suggestions. | **VERIFIED** | `SearchAutocompleteEngineTest.testDomainResolutionAndFiltering` |
| **AC-21** | Search history is strictly user-isolated by authenticated JWT subject claim. | **VERIFIED** | `SearchHistoryApiIntegrationTest.testUserHistoryIsolation` |
| **AC-22** | Contact PII (email, phone) in search snippets is redacted for public and unprivileged callers. | **VERIFIED** | `SnippetSanitizationTests.testSanitizeSnippetForAnonymous`, `testSanitizeSnippetForGeneralUser` |
| **AC-23** | Contact PII in snippets is preserved for authorized recruiters and platform administrators. | **VERIFIED** | `SnippetSanitizationTests.testSanitizeSnippetForRecruiter`, `testSanitizeSnippetForPlatformAdmin` |
| **AC-24** | Search governance admin endpoints are restricted exclusively to platform super administrators. | **VERIFIED** | `CompanyAdminAndOwnerPersonaTests.testCompanyAdminGovernanceAdminForbidden`, `PlatformAdminPersonaTests.testPlatformAdminGovernanceOverviewAllowed` |
| **AC-25** | Client-side search UI enforces role-aware affordances, requisition routing, and explanatory banners. | **VERIFIED** | `frontend/tests/module42-cross-role-search-verification.test.mjs` (8 tests pass) |

---

### Conclusion & Acceptance Certification
All 25 canonical acceptance criteria for **Module 42 — Cross-Role Search Permissions and Tenant Isolation Verification** are **100% verified** with concrete, reproducible automated test evidence across backend and frontend architectures. Zero defects, zero regressions, and zero bypassed security controls.

