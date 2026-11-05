# Module 22 — Test and Verification Report

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Automated Verification Summary

- **Maven Command:** `.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml`
- **`hyrrapp-search-service` Tests:** `289 run, 0 failures, 0 errors, 0 skipped` (`BUILD SUCCESS`)
- **Workspace Total Tests (`hyrrapp-search-service` + `hyrrapp-common` + `hyrrapp-jobs-service`):** `423 run, 0 failures, 0 errors, 0 skipped`

---

## 2. Module 22 Test Suites

### A. `SearchPaginationSortingFacetsTest` (4 Comprehensive Unit Tests)
1. **Pagination & Deep-Pagination Window Validation:** Verifies default `page=0, size=20`, boundary `page=199, size=50` (`(199+1)*50 = 10,000` allowed), rejection of `page=200, size=50` (`10,050 > 10,000`), and rejection of `size=0`.
2. **Sorting Allowlist & Deterministic Tie-Breaking:** Verifies `salary_desc` resolves to `attributes.salaryMax DESC` + `id ASC` tie-breaker on `SearchRequest`, rejects `salary_desc` for `COMPANY`, and rejects multi-field/unknown sort strings (`salary_desc,id_desc`).
3. **Structured Filter Validation & Query Construction:** Verifies `IN` (`workMode IN [REMOTE, HYBRID]` -> `TermsQuery`), `GTE`/`LTE` (`salaryMin`, `salaryMax` -> `RangeQuery`), `EQ` (`easyApply` -> `TermQuery`), rejection of `GTE` on boolean `easyApply`, and rejection of reversed salary ranges (`salaryMin > salaryMax`).
4. **Facet Registry Validation, Tenant Safety & OpenSearch Extraction:** Verifies rejection of unapproved/sensitive facet `ownerId`, verifies `DOCUMENT` facets (`documentCategory`, `verificationStatus`) include `TermsAggregation` (`size=10`) under mandatory `companyId=77` tenant filter, verifies bucket extraction, and verifies that missing/failed aggregations throw `SearchExecutionUnavailableException` rather than returning silent empty facets.

### B. `SearchPaginationSortingFacetsApiIntegrationTest` (3 `@SpringBootTest` MockMvc Integration Tests)
1. **Deterministic Multi-Page Sorting (`POST /api/v1/search`):** Verifies page 0 (`size=2`, `sort=salary_desc`) returns top 2 active jobs (`903`, `901`) with `hasMore=true, totalPages=2, countExact=true, sortDirection=DESC`, and page 1 returns the remaining active job (`902`) with `hasMore=false`.
2. **Structured `IN` + `GTE` Filtering & Facet Aggregation (`POST /api/v1/search`):** Verifies `workMode IN [REMOTE, HYBRID]` and `salaryMin GTE 2000000` with `facets=[workMode, employmentType, location]` and `sort=salary_asc`, confirming `CLOSED` job `904` is excluded from both results and facet bucket counts (`REMOTE: 2`, `HYBRID: 1`).
3. **Invalid Pagination, Sort & Facet Rejection (`POST /api/v1/search`):** Verifies deep pagination (`page=250, size=50`), entity-incompatible sort (`salary_desc` on `company`), and entity-incompatible facet (`workMode` on `company`) return `HTTP 400 VALIDATION_ERROR`.

