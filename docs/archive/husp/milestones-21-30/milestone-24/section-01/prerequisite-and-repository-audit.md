# Module 24 — Prerequisite and Repository Audit

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Module Title:** Search Query Planning and Execution Optimization  
**Audit Date:** 2026-11-02  

---

## 1. Prerequisite Modules Verification (Modules 01–23)

| Modules | Required Evidence | Verified Repository Status | Key Artifacts & Classes |
|---|---|---|---|
| **01–05** | Architecture, dependencies, configuration, API standards | **VERIFIED** | Java 21, Spring Boot, `opensearch-java:2.13.0`, `OpenSearchProperties`, `CorrelationContext` |
| **06** | Canonical search document model and entity registry | **VERIFIED** | `SearchDocumentEnvelope`, `SearchDocumentId`, `SearchEntityType`, `SearchEntityRegistry` |
| **07–10** | Domain-specific index mappings and searchable fields | **VERIFIED** | `jobs-index-v1.json`, `candidates-index-v1.json`, `companies-index-v1.json`, `documents-index-v1.json`, `SearchableFieldCatalog` |
| **11** | Index lifecycle, aliases, and multi-tenant index design | **VERIFIED** | `CanonicalIndexRegistry`, `SearchIndexAliasResolver`, `IndexLifecycleState` |
| **12–17** | Ingestion, reconciliation, validation, and consistency | **VERIFIED** | `SearchOutboxPublisher`, `SearchIngestionWorker`, `IndexReconciliationOrchestrator`, `SearchDataValidationOrchestrator` |
| **18** | Unified Search API and request validation | **VERIFIED** | `UnifiedSearchController` (`POST /api/v1/search`), `UnifiedSearchRequestValidator`, `ValidatedSearchCriteria` |
| **19** | Query normalization and text analysis | **VERIFIED** | `DefaultSearchQueryNormalizer`, `NormalizedSearchQuery` |
| **20** | Full-text retrieval and multi-field query engine | **VERIFIED** | `OpenSearchMultiFieldRetrievalEngine`, `OpenSearchMultiFieldQueryBuilder`, `OpenSearchHitResultMapper` |
| **21** | Query interpretation, synonyms, and typographical recovery | **VERIFIED** | `DefaultSearchQueryInterpreter`, `GovernedSynonymRegistry`, `ControlledTypoRecoveryEngine`, `InterpretedSearchQuery` |
| **22** | Search result pagination, sorting, and faceted filtering | **VERIFIED** | `SearchSortRegistry`, `SearchFilterFieldRegistry`, `SearchFacetRegistry`, `FacetGroupDto` |
| **23** | Universal search orchestration and result blending | **VERIFIED** | `DefaultUnifiedSearchExecutionAdapter`, `UniversalResultBlender`, `UniversalSearchHitDto`, `DomainExecutionSummary` |

---

## 2. Detailed Audit Findings Against Section 4 Questions

1. **Which query-processing components actually exist?**
   - `UnifiedSearchRequestValidator` (Module 18/22), `DefaultSearchQueryNormalizer` (Module 19), `DefaultSearchQueryInterpreter` (Module 21), `OpenSearchMultiFieldQueryBuilder` (Module 20/21/22), `OpenSearchMultiFieldRetrievalEngine` (Module 20/22), `DefaultUnifiedSearchExecutionAdapter` (Module 18–23), and `UniversalResultBlender` (Module 23).
   - No dedicated query-planning component (`com.hyrrapp.search.planning`) existed prior to Module 24.
2. **Which retrieval capabilities are implemented and verified?**
   - Dual-mode retrieval: OpenSearch multi-field lexical + keyword + raw subfield + governed synonym/typo expansion (`OpenSearchMultiFieldRetrievalEngine`) across `JOB`, `COMPANY`, `CANDIDATE`, and `DOCUMENT`, plus local projection fallback (`SearchService` + JPA projections) for `JOB`, `COMPANY`, and `CANDIDATE`.
3. **Which OpenSearch mappings and field registries are authoritative for search?**
   - `SearchableFieldCatalog` is authoritative for searchable fields, boosts, and `_source` projections.
   - `SearchFilterFieldRegistry`, `SearchSortRegistry`, and `SearchFacetRegistry` are authoritative for filters, sorts, and facets.
4. **Which query parameters have bounded validation?**
   - Query length (`<= 200` chars), token count (`<= 16`), entity types (`<= 5`), page (`>= 0`), size (`1..50`), deep pagination (`(page + 1) * size <= 10,000`), filter count (`<= 10`), facet count (`<= 5`), and facet buckets (`<= 25`).
5. **Whether query costs, timeouts, and execution durations are measurable?**
   - Per-domain execution latency (`durationMs`) is measured via `System.nanoTime()` in `DefaultUnifiedSearchExecutionAdapter` and `OpenSearchMultiFieldRetrievalEngine`.
   - Complexity signals (domain count, token count, searchable field count, filter count, facet count, synonym/typo expansion count, page size, pagination window depth) are all deterministically measurable before query dispatch.
6. **Whether domain retrieval supports bounded execution and cancellation?**
   - OpenSearch queries enforce a request-level timeout (`timeoutMs + "ms"`), `size`, `from`, `trackTotalHits(10_000)`, and `_source` field projections.
   - Multi-domain orchestration can enforce a per-domain timeout and a total orchestration time budget (`totalOrchestrationBudgetMs`), marking remaining domains `TIMED_OUT` if the request budget is exhausted.
7. **Whether facet and aggregation requests have established limits?**
   - `SearchFacetRegistry` enforces `MAX_REQUESTED_FACETS = 5` and `MAX_BUCKETS_PER_FACET = 25`.
8. **How Module 23 handles per-domain execution and partial failures?**
   - `DefaultUnifiedSearchExecutionAdapter` records `DomainExecutionSummary` per domain, isolates `SearchExecutionUnavailableException` into `PARTIAL_SUCCESS` (`partialResults = true`, `countExact = false`) when at least one domain succeeds, throws `HTTP 503` when all domains fail, and never swallows `AccessDeniedException` (`403`) or `SearchRequestValidationException` (`400`).
9. **Whether authorization and tenant filters are applied before retrieval?**
   - Yes. `UnifiedSearchRequestValidator` enforces role-based access to `CANDIDATE` and `DOCUMENT` and resolves server-side `effectiveTenantId` before retrieval; `OpenSearchMultiFieldQueryBuilder` adds mandatory `visibility`, `status`/`searchable`, and `companyId` term filters inside `bool.filter`.
10. **Identified Inefficiencies to Optimize in Module 24:**
    - **Redundant Alias Resolution:** `aliasResolver.resolveReadAlias(type)` was invoked both in `DefaultUnifiedSearchExecutionAdapter` and again inside `OpenSearchMultiFieldQueryBuilder.buildSearchRequest(...)`.
    - **Repeated Field Catalog Stream Allocations:** `SearchableFieldCatalog.getAnalyzedTextFields(...)`, `getKeywordAndRawFields(...)`, and boosted field expressions (`field^boost`) were re-streamed and allocated on every domain query instead of being pre-computed as immutable lists at catalog initialization.
    - **Unscoped Per-Domain Filter & Facet Lists:** `ValidatedSearchCriteria` passed the global filter and facet lists to every domain instead of pre-planning domain-specific `applicableFilters` and `applicableFacets` in a `DomainExecutionPlan`.
    - **Client-Order Domain Execution:** Domains were executed in the arbitrary order supplied by the client request rather than canonical priority order (`JOB` -> `COMPANY` -> `CANDIDATE` -> `DOCUMENT`), which meant lower-priority domains could consume orchestration budget before higher-priority domains.
    - **Lack of Unified Complexity Cost Gate:** While individual parameters had bounds, combinations of high domain fan-out + maximum tokens + maximum expansions + maximum filters + maximum facets + deep pagination lacked a unified complexity score gate (`SearchQueryPlanner`).

