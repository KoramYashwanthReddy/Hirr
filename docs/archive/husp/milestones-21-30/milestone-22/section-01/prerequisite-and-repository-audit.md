# Module 22 — Prerequisite and Repository Audit

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Executive Summary

This prerequisite audit inspects the actual HirrApp repository and verified deliverables from Modules 01–21 prior to implementing **Module 22 — Search Result Pagination, Sorting, and Faceted Filtering**.

---

## 2. Relevant Repository Packages and Components

| Package / Class | Module Origin | Role & Current State |
| :--- | :--- | :--- |
| `com.hyrrapp.search.api.UnifiedSearchRequest` | Module 18 | Public `POST /api/v1/search` request DTO (`query`, `entityTypes`, `filters`, `page`, `size`, `sort`, `tenantId`). |
| `com.hyrrapp.search.api.UnifiedSearchResponse` | Module 18 | Public `POST /api/v1/search` response DTO (`correlationId`, `query`, `requestedEntityTypes`, `executionStatus`, `totalCount`, `page`, `size`, `sort`, `appliedFilters`, `categories`). |
| `com.hyrrapp.search.api.UnifiedSearchRequestValidator` | Modules 18, 19, 21 | Server-side validator enforcing query normalization, entity allowlists, basic pagination (`page`, `size`), sort allowlist, filter validation, and tenant boundaries. |
| `com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer` | Module 19 | Deterministic Unicode NFC, diacritic folding, and technical-token normalization (`NormalizedSearchQuery`). |
| `com.hyrrapp.search.interpretation.DefaultSearchQueryInterpreter` | Module 21 | Single-pass governed synonym expansion and conservative typographical recovery (`InterpretedSearchQuery`). |
| `com.hyrrapp.search.retrieval.OpenSearchMultiFieldQueryBuilder` | Modules 20, 21 | Typed OpenSearch `SearchRequest` builder using `opensearch-java:2.13.0`. Currently lacks explicit `.sort(...)` clauses, `.aggregations(...)` facet requests, and full `IN` / `GTE` / `LTE` filter operator dispatch. |
| `com.hyrrapp.search.retrieval.OpenSearchMultiFieldRetrievalEngine` | Module 20 | Executes `SearchRequest` against `OpenSearchClient` and maps hits via `OpenSearchHitResultMapper`. Currently does not extract or validate facet aggregations. |
| `com.hyrrapp.search.engine.LocalProjectionSearchEngine` | Modules 18–21 | Local PostgreSQL/H2 projection fallback engine for `JOB`, `COMPANY`, and `CANDIDATE`. |
| `com.hyrrapp.search.document.SearchEntityRegistry` | Modules 06–10 | Registers canonical metadata for `JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, and `RECRUITMENT_CONTENT`. |

---

## 3. Existing Pagination and Sorting Behavior (Audit Findings)

1. **Pagination (`UnifiedSearchRequestValidator` & `OpenSearchMultiFieldQueryBuilder`):**
   - Uses zero-based page indexing (`page = 0` default, `size = 20` default, `MIN_PAGE_SIZE = 1`, `MAX_PAGE_SIZE = 50`, `MAX_PAGE_INDEX = 500`).
   - **Gap Found:** While `page <= 500` and `size <= 50` are checked individually, `page = 500` with `size = 50` produces `offset + size = 25,050`, which exceeds OpenSearch's `index.max_result_window` (`10,000`). Previously, `OpenSearchMultiFieldQueryBuilder` silently clamped `from` to `10,000 - size` instead of rejecting deep-pagination requests (`(page + 1L) * size > 10_000`) at validation time (`Section 5.1` & `5.3`).
   - **Gap Found:** `CategoryResultDto` and `UnifiedSearchResponse` do not yet expose explicit `hasMore`, `totalPages`, `countExact`, `sortDirection`, or `facets` metadata.
2. **Sorting (`OpenSearchMultiFieldQueryBuilder` & `LocalProjectionSearchEngine`):**
   - **Gap Found:** `OpenSearchMultiFieldQueryBuilder.buildSearchRequest(...)` never attached `.sort(...)` options to the OpenSearch `SearchRequest`, relying on implicit `_score` order without a deterministic tie-breaker (`id ASC`).
   - **Gap Found:** `UnifiedSearchRequestValidator` checked a flat `ALLOWED_SORT_VALUES` set without verifying whether the requested sort option is valid for the requested `entityTypes` (e.g., sorting `COMPANY` by `salary_desc` or `CANDIDATE` by `salary_asc` was not rejected).
   - **Gap Found:** `LocalProjectionSearchEngine` did not apply deterministic secondary tie-breaking (`id ASC`) when primary scores or sort values were equal.

---

## 4. Verified Search Domains and OpenSearch Mappings (`src/main/resources/opensearch/mappings/`)

| Domain | Mapping File | Verified Keyword / Raw Fields | Verified Numeric / Boolean / Date Fields |
| :--- | :--- | :--- | :--- |
| `JOB` | `jobs-index-v1.json` | `id`, `entityType`, `visibility`, `companyId`, `title.raw`, `attributes.companyName.raw`, `attributes.workMode`, `attributes.employmentType`, `attributes.experienceLevel`, `attributes.department.raw`, `attributes.location.raw`, `attributes.skills`, `attributes.currency`, `attributes.status` | `sourceId` (`long`), `sourceUpdatedAt` (`date`), `indexedAt` (`date`), `attributes.salaryMin` (`integer`), `attributes.salaryMax` (`integer`), `attributes.applicantCount` (`integer`), `attributes.easyApply` (`boolean`) |
| `CANDIDATE` | `candidates-index-v1.json` | `id`, `entityType`, `visibility`, `companyId`, `title.raw`, `attributes.headline.raw`, `attributes.location.raw`, `attributes.skills`, `attributes.currentCompany.raw` | `sourceId` (`long`), `sourceUpdatedAt` (`date`), `indexedAt` (`date`), `attributes.userId` (`long`), `attributes.experienceYears` (`integer`), `attributes.publicProfile` (`boolean`), `attributes.searchable` (`boolean`) |
| `COMPANY` | `companies-index-v1.json` | `id`, `entityType`, `visibility`, `companyId`, `title.raw`, `attributes.industry`, `attributes.location.raw`, `attributes.website`, `attributes.sizeRange`, `attributes.status` | `sourceId` (`long`), `sourceUpdatedAt` (`date`), `indexedAt` (`date`), `attributes.activeJobsCount` (`integer`), `attributes.verified` (`boolean`) |
| `DOCUMENT` | `documents-index-v1.json` | `id`, `entityType`, `visibility`, `companyId`, `title.raw`, `attributes.documentCategory`, `attributes.originalFilename.raw`, `attributes.mimeType`, `attributes.verificationStatus` | `sourceId` (`long`), `sourceUpdatedAt` (`date`), `indexedAt` (`date`), `attributes.fileSize` (`long`), `attributes.candidateId` (`long`), `attributes.applicationId` (`long`), `attributes.ownerId` (`long`), `attributes.isActive` (`boolean`), `attributes.isPublic` (`boolean`) |

---

## 5. Supported Filterable Fields & Operators (Allowlist)

All structured filters are validated against `SearchFilterFieldRegistry` before query construction:
- **`JOB`:** `workMode` (`EQ`, `IN`), `employmentType` (`EQ`, `IN`), `experienceLevel` (`EQ`, `IN`), `location` (`EQ`, `IN`), `department` (`EQ`, `IN`), `skills` (`EQ`, `IN`), `company` (`EQ`, `IN`), `companyId` (`EQ`, `IN`), `salaryMin` (`EQ`, `GTE`, `LTE`), `salaryMax` (`EQ`, `GTE`, `LTE`), `easyApply` (`EQ`), `status` (`EQ`).
- **`COMPANY`:** `industry` (`EQ`, `IN`), `location` (`EQ`, `IN`), `sizeRange` (`EQ`, `IN`), `verified` (`EQ`), `status` (`EQ`).
- **`CANDIDATE`:** `location` (`EQ`, `IN`), `skills` (`EQ`, `IN`), `experienceYears` (`EQ`, `GTE`, `LTE`), `publicProfile` (`EQ`), `searchable` (`EQ`).
- **`DOCUMENT`:** `documentCategory` (`EQ`, `IN`), `verificationStatus` (`EQ`, `IN`), `mimeType` (`EQ`, `IN`), `companyId` (`EQ`), `candidateId` (`EQ`, `IN`), `applicationId` (`EQ`, `IN`), `isActive` (`EQ`).

---

## 6. Supported Sortable Fields & Tie-Breaking (Allowlist)

All sort options are validated against `SearchSortRegistry` and always append `id ASC` (`sourceId ASC` in local projections) as the deterministic tie-breaker:
- **`relevance` (default, all domains):** `_score DESC`, tie-breaker `id ASC`.
- **`date_desc` / `recent` / `createdat` / `updatedat` (all domains):** `sourceUpdatedAt DESC` (`missing: _last`), tie-breaker `id ASC`.
- **`date_asc` (all domains):** `sourceUpdatedAt ASC` (`missing: _last`), tie-breaker `id ASC`.
- **`title_asc` / `name` / `name_asc` (`JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`):** `title.raw ASC` (`missing: _last`), tie-breaker `id ASC`.
- **`title_desc` / `name_desc` (`JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`):** `title.raw DESC` (`missing: _last`), tie-breaker `id ASC`.
- **`salary_desc` / `salary_high` (`JOB` only):** `attributes.salaryMax DESC` (`missing: _last`), tie-breaker `id ASC`.
- **`salary_asc` / `salary_low` (`JOB` only):** `attributes.salaryMin ASC` (`missing: _last`), tie-breaker `id ASC`.
- **`experience_desc` / `experienceyears` (`CANDIDATE` only):** `attributes.experienceYears DESC` (`missing: _last`), tie-breaker `id ASC`.
- **`experience_asc` (`CANDIDATE` only):** `attributes.experienceYears ASC` (`missing: _last`), tie-breaker `id ASC`.
- **`active_jobs_desc` (`COMPANY` only):** `attributes.activeJobsCount DESC` (`missing: _last`), tie-breaker `id ASC`.
- **`file_size_desc` (`DOCUMENT` only):** `attributes.fileSize DESC` (`missing: _last`), tie-breaker `id ASC`.

---

## 7. Candidate Facet Fields and Privacy Classifications (`SearchFacetRegistry`)

| Public Facet Key | Entity Type | OpenSearch Field | Max Buckets | Privacy Classification |
| :--- | :--- | :--- | :--- | :--- |
| `workMode` | `JOB` | `attributes.workMode` | `10` | `PUBLIC` |
| `employmentType` | `JOB` | `attributes.employmentType` | `10` | `PUBLIC` |
| `experienceLevel` | `JOB` | `attributes.experienceLevel` | `10` | `PUBLIC` |
| `location` | `JOB`, `COMPANY`, `CANDIDATE` | `attributes.location.raw` | `15` | `PUBLIC` (`JOB`/`COMPANY`), `RECRUITER_VISIBLE` (`CANDIDATE`) |
| `department` | `JOB` | `attributes.department.raw` | `15` | `PUBLIC` |
| `company` | `JOB` | `attributes.companyName.raw` | `15` | `PUBLIC` |
| `skills` | `JOB`, `CANDIDATE` | `attributes.skills` | `20` | `PUBLIC` (`JOB`), `RECRUITER_VISIBLE` (`CANDIDATE`) |
| `industry` | `COMPANY` | `attributes.industry` | `15` | `PUBLIC` |
| `sizeRange` | `COMPANY` | `attributes.sizeRange` | `10` | `PUBLIC` |
| `documentCategory` | `DOCUMENT` | `attributes.documentCategory` | `10` | `TENANT_RESTRICTED` (requires Recruiter/Admin + `companyId`) |
| `verificationStatus` | `DOCUMENT` | `attributes.verificationStatus` | `10` | `TENANT_RESTRICTED` (requires Recruiter/Admin + `companyId`) |
| `mimeType` | `DOCUMENT` | `attributes.mimeType` | `10` | `TENANT_RESTRICTED` (requires Recruiter/Admin + `companyId`) |

**Strictly Prohibited Facets:** `ownerId`, `fileChecksum`, `userId`, `candidateId`, `applicationId`, `email`, `phone`, or any unindexed/sensitive attribute.

---

## 8. Implementation and Test Plan

1. Create `com.hyrrapp.search.navigation` containing `SearchSortOption`, `SearchSortRegistry`, `SearchFilterFieldDefinition`, `SearchFilterFieldRegistry`, `SearchFacetDefinition`, `SearchFacetRegistry`, and `FacetGroupDto`.
2. Extend `UnifiedSearchRequest`, `ValidatedSearchCriteria`, `CategoryResultDto`, and `UnifiedSearchResponse` with optional `facets` request list, `sortDirection`, `hasMore`, `totalPages`, `countExact`, and typed `Map<String, FacetGroupDto> facets`.
3. Update `UnifiedSearchRequestValidator` to enforce deep-pagination offset bounds (`(page + 1L) * size <= 10_000`), entity-specific sort validation, operator-per-field validation (`EQ`, `IN`, `GTE`, `LTE`), range reversal checks, and facet allowlist validation.
4. Update `OpenSearchMultiFieldQueryBuilder` and `OpenSearchMultiFieldRetrievalEngine` to attach deterministic `.sort(...)` with `id ASC` tie-breaker, `.trackTotalHits(...)`, structured `IN`/`GTE`/`LTE`/`EQ` filters, and bounded `TermsAggregation` facets scoped to the exact authorized query.
5. Update `LocalProjectionSearchEngine`, `SearchService`, and `DefaultUnifiedSearchExecutionAdapter` so local projection execution also enforces identical structured filters (`IN`, `GTE`, `LTE`, `EQ`), deterministic sorting with `id ASC` tie-breaker, pagination metadata (`hasMore`, `totalPages`, `countExact`), and authorization-safe facet aggregation.
6. Implement comprehensive unit and integration tests for pagination, sorting, structured filtering, and faceted aggregations.

