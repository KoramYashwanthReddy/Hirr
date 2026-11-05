# HUSP Module 26 — Prerequisite and Repository Audit

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Module Title:** People and Candidate Relevance Ranking  
**Audit Date:** 2026-11-02  

---

## 1. Prerequisite Modules Verification (Modules 01–25)

| Module | Required Evidence | Verified Repository Status | Key Classes & Files Inspected |
|---|---|---|---|
| **06** | Canonical search document model and entity registry | **VERIFIED** | `SearchEntityType` (`CANDIDATE`), `SearchEntityRegistry`, `SearchDocumentEnvelope`, `SearchDocumentId` |
| **07** | People and candidate search index | **VERIFIED** | `src/main/resources/opensearch/mappings/candidates-index-v1.json`, `SearchableFieldCatalog` |
| **11** | Index lifecycle and tenant isolation | **VERIFIED** | `CanonicalIndexRegistry` (`hirrapp_candidates_v1`, read alias `hirrapp_candidates_read`), `SearchIndexAliasResolver` |
| **17** | Source-to-index consistency and data validation | **VERIFIED** | `SearchDataValidationOrchestrator`, `CandidateSearchProjection` (`search_candidate_projections`) |
| **18** | Search API request and response contracts | **VERIFIED** | `UnifiedSearchController`, `UnifiedSearchRequestValidator`, `CandidateSearchResultDto` |
| **20** | Retrieval implementation and score semantics | **VERIFIED** | `OpenSearchMultiFieldRetrievalEngine`, `OpenSearchMultiFieldQueryBuilder`, `OpenSearchHitResultMapper`, `LocalProjectionSearchEngine` |
| **22** | Sorting and pagination contracts | **VERIFIED** | `SearchSortRegistry`, `SearchSortOption` (`relevance`, `title_asc`, `title_desc`, `experience_desc`, `experience_asc`), `SearchFacetRegistry` |
| **23** | Universal search orchestration and result blending | **VERIFIED** | `DefaultUnifiedSearchExecutionAdapter`, `UniversalResultBlender` |
| **24** | Query planning and execution optimization | **VERIFIED** | `DefaultSearchQueryPlanner`, `DomainExecutionPlan` |
| **25** | Shared ranking framework and ranking contract | **VERIFIED** | `SearchRelevanceRankingEngine`, `DomainRankingStrategy`, `RankingCandidate`, `ValidatedRelevanceScore`, `SearchRankingProperties` |

---

## 2. Detailed Audit Findings (Section 4 Questions)

### 2.1 Which people and candidate entity types are actually indexed?
- Only `SearchEntityType.CANDIDATE` (`code = "candidate"`, request aliases `"candidate"`, `"candidates"`, `"people"`, `"talent"`) is registered as a people/candidate search domain in `SearchEntityRegistry` and `CanonicalIndexRegistry`.
- Recruiter, company admin, and platform admin user accounts are authentication principals (`SearchPrincipal`) and are **not** indexed as separate people search entities.
- Interviews and evaluations are not indexed as independent search result types.

### 2.2 Which fields exist in the canonical candidate search document and DTO?
In `candidates-index-v1.json`, `SearchableFieldCatalog`, `CandidateSearchProjection`, and `CandidateSearchResultDto`:

| Logical Field | OpenSearch Path | OpenSearch Type & Analyzer | DTO Field (`CandidateSearchResultDto`) | Role in Search & Ranking |
|---|---|---|---|---|
| `id` | `id` / `sourceId` | `keyword` / `long` | `Long id` | Canonical identity & deterministic tie-breaker (`id ASC`) |
| `userId` | `attributes.userId` | `long` | `Long userId` | Reference metadata only (**never** a ranking signal) |
| `fullName` | `title` / `title.raw` | `text` (`candidate_name_analyzer`) + `keyword` | `String fullName` | Searchable for name lookup; **excluded from post-retrieval ranking boosts** as an identity proxy |
| `headline` | `attributes.headline` / `.raw` | `text` (`candidate_text_analyzer`) + `keyword` | `String headline` | Searchable professional role/title; **approved ranking signal** |
| `skills` | `attributes.skills` / `attributes.skillsText` | `keyword` (`candidate_keyword_normalizer`) + `text` | `List<String> skills` | Searchable technical/domain skills; **approved ranking signal** |
| `location` | `attributes.location` / `.raw` | `text` (`candidate_name_analyzer`) + `keyword` | `String location` | Searchable & filterable geographic location; **approved ranking signal** |
| `experienceYears` | `attributes.experienceYears` | `integer` | `Integer experienceYears` | Filterable (`GTE`/`LTE`/`EQ`) and explicitly sortable (`experience_desc`/`experience_asc`); **not** used as an unconditional seniority boost to avoid age/seniority bias |
| `currentCompany` | `attributes.currentCompany` / `.raw` | `text` (`candidate_name_analyzer`) + `keyword` | `String currentCompany` | Searchable employer text in retrieval; **not** boosted post-retrieval to avoid employer pedigree bias |
| `content` | `content` | `text` (`candidate_text_analyzer`) | *(Not projected in DTO)* | Full-text summary indexed in OpenSearch; contributes via `hit.score()` |
| `avatarUrl` | `attributes.avatarUrl` | `keyword` (`index: false`) | `String avatarUrl` | Display metadata only (**strictly prohibited** as a ranking signal) |
| `publicProfile` | `attributes.publicProfile` | `boolean` | *(Enforced in filter/mapper)* | Mandatory visibility gate (`true` required) |
| `searchable` | `attributes.searchable` | `boolean` | *(Enforced in filter/mapper)* | Mandatory eligibility gate (`true` required) |

### 2.3 Which query-match signals and retrieval scores are available?
- **Primary Retrieval Score (`CandidateSearchResultDto.score`)**:
  - In OpenSearch mode, `hit.score()` reflects the multi-field BM25 relevance across `title`, `attributes.headline`, `attributes.skills`, `attributes.skillsText`, `attributes.currentCompany`, `attributes.location`, and `content`, including Module 21 synonym (`0.75x`) and typo-recovery (`0.60x`) discounts.
  - In Local Projection mode (`LocalProjectionSearchEngine.calculateCandidateRelevance`), `score` reflects weighted token/phrase matches across `fullName`, `skills`, `headline`, and `currentCompany`.
- **Structured Query-to-Candidate Field Signals on `CandidateSearchResultDto`**:
  - Normalized query tokens (`NormalizedSearchQuery.getTokens()`) and bounded synonym alternatives (`InterpretedSearchQuery.getSynonymAlternatives()`) can be deterministically compared against `CandidateSearchResultDto.skills`, `headline`, and `location`.

### 2.4 Which ranking strategy is currently registered for the people domain?
- Prior to Module 26, no `DomainRankingStrategy` bean was registered for `SearchEntityType.CANDIDATE`, so `SearchRelevanceRankingEngine` used `BASELINE_RETRIEVAL_SCORE_V1`.

### 2.5 How do roles, visibility, and tenant isolation work for candidate search?
- **Role-Based Access Control (RBAC)**:
  - Enforced in `UnifiedSearchRequestValidator`, `OpenSearchMultiFieldQueryBuilder.enforceDomainAndTenantSecurity`, and `SearchServiceImpl.searchCandidates`: only principals with `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, or `ROLE_INTERNAL_SERVICE` may search `CANDIDATE`. Regular `ROLE_CANDIDATE` / `ROLE_USER` principals receive `AccessDeniedException` (HTTP 403).
- **Candidate Visibility Gate**:
  - Enforced at retrieval time in both OpenSearch (`visibility == "PUBLIC"`, `attributes.searchable == true`, `attributes.publicProfile == true`, `visibility != "DELETED"`) and `LocalProjectionSearchEngine` (`Boolean.TRUE.equals(c.getSearchable()) && Boolean.TRUE.equals(c.getPublicProfile())`), plus a secondary guard in `OpenSearchHitResultMapper.mapCandidateHits`.

### 2.6 Does pagination occur before or after ranking?
- **OpenSearch Mode**: OpenSearch executes multi-field BM25 scoring (or explicit field sorting + `id ASC` tie-breaking) and returns the requested page window `[from, from + size]`; `SearchRelevanceRankingEngine` ranks the retrieved candidates within that bounded window when `sortOption.isRelevanceSort()` is `true`, and preserves explicit sort order when `sortOption.isRelevanceSort()` is `false`.
- **Local Projection Mode**: `DefaultUnifiedSearchExecutionAdapter.executeLocalProjectionDomain` retrieves up to `domainPlan.getCandidateRetrievalLimit()` (`LOCAL_SCAN_CAPACITY = 250`), filters eligible candidates, applies `SearchRelevanceRankingEngine.rankDomainItems(CANDIDATE, ...)` across the full bounded candidate set, and then slices the page `[page * size, (page + 1) * size]` via `paginateAndBuildCategoryResult`.

