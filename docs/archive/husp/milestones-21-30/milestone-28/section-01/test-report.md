# HUSP Module 28 — Test Report

## 1. Test Execution Summary

* **Date**: November 2026
* **Environment**: Java 21, Spring Boot 4.1.1, Maven 3.9+
* **Module**: `hyrrapp-search-service`
* **Test Suite**: Automated Unit & MockMvc Integration Tests
* **Total Tests Run**: 360
* **Failures**: 0
* **Errors**: 0
* **Skipped**: 0
* **Status**: **PASS (100% Green)**

---

## 2. Test Classes & Coverage for Module 28

| Test Class | Focus Area | Tests | Status |
|---|---|---|---|
| `CompanyRelevanceRankingStrategyTest` | Unit tests for company ranking: phrase match, token match, industry, location, description, lifecycle guard (`ACTIVE`), commercial neutrality, and explicit sort | 10 | PASS |
| `DocumentRelevanceRankingStrategyTest` | Unit tests for document ranking: phrase match, category match, filename match, lifecycle guard (`isActive`), tenant isolation, candidate privacy, and explicit sort | 9 | PASS |
| `CompanyAndDocumentRankingApiIntegrationTest` | MockMvc `@SpringBootTest` end-to-end integration tests for `POST /api/v1/search` with company projection repository, deterministic tie-breaking, inactive exclusion, and explicit sorting | 2 | PASS |
| `CandidateRelevanceRankingStrategyTest` | Regression suite for candidate ranking (Module 26) | 12 | PASS |
| `JobRelevanceRankingStrategyTest` | Regression suite for job ranking (Module 27) | 12 | PASS |
| `SearchRelevanceRankingEngineTest` | Regression suite for shared ranking framework (Module 25) | 16 | PASS |
| `UnifiedSearchApiIntegrationTest` + Suites | Regression suite for Modules 18–24 | 299 | PASS |
| **Total** | | **360** | **PASS** |

---

## 3. Key Test Verifications

1. **Commercial Neutrality Verified**:
   `testCommercialNeutrality` proved that two companies with identical query alignment receive identical composite scores (12.50d) regardless of verified status, active jobs count, or company size.
2. **Tenant Boundary Verified**:
   `testCrossTenantDocumentIsolation` proved that a document belonging to tenant `20L` queried under tenant `10L` context receives a `null` composite score and `MISSING_OR_UNUSABLE_SCORE` tier.
3. **Candidate Privacy Verified**:
   `testCandidatePrivacyAndNeutrality` proved that candidate document scores are strictly independent of candidate IDs, file sizes, or mime types.
4. **Deterministic Tie-Breaking Verified**:
   `ordersStrongCompanyMatchesFirstTieBreaksDeterministicallyAndExcludesInactiveCompanies` verified that identical score matches are ordered deterministically by `id ASC`.

