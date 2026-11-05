# Module 25 — Prerequisite and Repository Audit

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Module Title:** Relevance Scoring and Ranking Framework  
**Audit Date:** 2026-11-02  

---

## 1. Prerequisite Modules Audit (Modules 01–24)

| Modules | Required Evidence | Verified Repository Status | Key Artifacts & Classes |
|---|---|---|---|
| **01–05** | Architecture, dependencies, conventions, configuration | **VERIFIED** | Java 21, Spring Boot, `OpenSearchProperties`, `CorrelationContext` |
| **06** | Canonical search document model and entity registry | **VERIFIED** | `SearchDocumentEnvelope`, `SearchDocumentId`, `SearchEntityType`, `SearchEntityRegistry` |
| **07–10** | Domain mappings, searchable fields, document metadata | **VERIFIED** | `jobs-index-v1.json`, `candidates-index-v1.json`, `companies-index-v1.json`, `documents-index-v1.json`, `SearchableFieldCatalog` |
| **11** | Index lifecycle and tenant-aware index design | **VERIFIED** | `CanonicalIndexRegistry`, `SearchIndexAliasResolver`, `IndexLifecycleState` |
| **12–17** | Index synchronization and data consistency | **VERIFIED** | `SearchOutboxPublisher`, `SearchIngestionWorker`, `IndexReconciliationOrchestrator`, `SearchDataValidationOrchestrator` |
| **18** | Unified Search API contract | **VERIFIED** | `UnifiedSearchController` (`POST /api/v1/search`), `UnifiedSearchRequestValidator`, `UnifiedSearchResponse` |
| **19–21** | Query normalization, interpretation, and retrieval inputs | **VERIFIED** | `DefaultSearchQueryNormalizer`, `DefaultSearchQueryInterpreter`, `OpenSearchMultiFieldQueryBuilder` |
| **22** | Pagination, sorting, filters, and facets | **VERIFIED** | `SearchSortRegistry`, `SearchSortOption`, `SearchFilterFieldRegistry`, `SearchFacetRegistry` |
| **23** | Cross-domain orchestration and result blending | **VERIFIED** | `DefaultUnifiedSearchExecutionAdapter`, `UniversalResultBlender`, `UniversalSearchHitDto`, `DomainExecutionSummary` |
| **24** | Query planning and execution optimization | **VERIFIED** | `DefaultSearchQueryPlanner`, `SearchExecutionPlan`, `DomainExecutionPlan`, `QueryComplexityEstimate` |

---

## 2. Detailed Findings for Section 4 Questions

1. **Which retrieval scores are available?**
   - **OpenSearch Retrieval Mode (`OpenSearchHitResultMapper`):** Populates `Double score` (`hit.score()`) on `JobSearchResultDto`, `CompanySearchResultDto`, `CandidateSearchResultDto`, and `DocumentSearchResultDto`. When sorting by a non-relevance field (`date_desc`, `salary_desc`, `title_asc`), OpenSearch returns `hit.score() == null`.
   - **Local Projection Mode (`LocalProjectionSearchEngine`):** Computes a deterministic lexical match score (`double`, `>= 0.0`) based on title/name/headline/skill/description matches and populates `Double score` on `JobSearchResultDto`, `CompanySearchResultDto`, and `CandidateSearchResultDto`.
2. **What do those scores actually represent?**
   - In OpenSearch mode, `hit.score()` is a non-negative floating-point BM25 + field-boost (`multi_match` `best_fields` + `terms`/`term` keyword boosts + governed synonym/typo boosts `0.75x`/`0.60x`) lexical relevance score within a single domain index family.
   - In Local Projection mode, `score` is a weighted lexical substring/token match score (`title=10.0`, `skills/industry=5.0`, `location/company=3.0`, `description=2.0`, `base=1.0`).
3. **Are scores from different indexes or domains comparable?**
   - **No.** Each OpenSearch index family (`hirrapp_jobs_v1`, `hirrapp_companies_v1`, `hirrapp_candidates_v1`, `hirrapp_documents_v1`) has independent term frequency (TF), inverse document frequency (IDF), document length statistics, and field boost catalogs. Raw scores across domains are mathematically incomparable.
4. **Which result fields are approved for ranking?**
   - Verified retrieval score (`score`), canonical entity identity (`id` / `SearchDocumentId`), and explicit sort fields registered in `SearchSortRegistry` (`postedAt`/`updatedAt`, `salaryMax`/`salaryMin`, `title`/`name`/`fullName`, `applicantCount`, `activeJobsCount`, `experienceYears`). Sensitive or demographic attributes are strictly prohibited.
5. **How is explicit user-selected sorting represented?**
   - Represented via `SearchSortOption` resolved by `SearchSortRegistry` (`relevance`, `date_desc`, `date_asc`, `salary_desc`, `salary_asc`, `title_asc`, `title_desc`, `applicants_desc`, `active_jobs_desc`, `experience_desc`, `experience_asc`), where `sortOption.isRelevanceSort()` is `true` only for `relevance`.
6. **Does result blending currently use relevance scores?**
   - `UniversalResultBlender` avoids raw cross-domain score comparison by using **Rank-Priority Interleaving** (`domainRank ASC`, `domainPriority ASC`, `canonicalId ASC`) for relevance sorts, while using `rawScore` only as a tie-breaker when deduplicating identical `canonicalId` entries.
7. **Does domain-specific ranking logic already exist?**
   - Baseline lexical field boosts exist in `SearchableFieldCatalog` and `LocalProjectionSearchEngine`. However, before Module 25:
     - There was no shared `com.hyrrapp.search.ranking` contract or domain strategy registry (`DomainRankingStrategy`) for Modules 26–29 to extend.
     - `DefaultUnifiedSearchExecutionAdapter`'s local comparators (`Comparator.comparingDouble(j -> j.getScore())`) could throw `NullPointerException` if `getScore()` was `null` and did not sanitize `NaN`, `Infinity`, or negative scores.
8. **Do configuration conventions support ranking settings?**
   - Yes, `@ConfigurationProperties(prefix = "hyrrapp.search.ranking")` with `@PostConstruct` startup validation matches `SearchQueryPlanningProperties` (Module 24) and `SearchInterpretationProperties` (Module 21).
9. **How can ranking preserve pagination and response metadata?**
   - In OpenSearch mode, OpenSearch executes primary sorting + `id ASC` tie-breaking before slicing `[from, from + size]`; the ranking framework validates/sanitizes scores and applies intra-page baseline or domain-strategy ranking when `sortOption.isRelevanceSort()` is true without invalidating total counts or pagination windows, and preserves explicit user-selected sort ordering untouched when `!sortOption.isRelevanceSort()`.
   - In Local Projection mode, the ranking framework ranks bounded eligible candidates before slicing `[page * size, (page + 1) * size]` when `sortOption.isRelevanceSort()` is true, and preserves explicit sort comparators when an explicit sort is selected.
10. **Which prerequisite components remain incomplete?**
    - None blocking Module 25. Domain-specific ranking formulas belong to Modules 26–29, ranking governance to Module 30, and relevance benchmarking to Module 31.

