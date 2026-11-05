# HUSP Module 27 — Prerequisite and Repository Audit

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 27 of 60  
**Phase:** 5 — Enterprise Relevance and Ranking  
**Module Title:** Job and Recruitment Relevance Ranking  
**Audit Date:** 2026-11-02  

---

## 1. Prerequisite Modules Verification (Modules 01–26)

| Module | Responsibility | Verified Status | Repository Evidence |
|---|---|---|---|
| **06** | Canonical Search Document Model and Entity Registry | **VERIFIED** | `SearchEntityType.JOB` (`code = "job"`), `SearchEntityRegistry`, `SearchDocumentEnvelope`, `SearchDocumentId` (`job:<id>`) |
| **08** | Jobs and Job Requisition Search Index | **VERIFIED** | `src/main/resources/opensearch/mappings/jobs-index-v1.json`, `CanonicalIndexRegistry` (`hirrapp_jobs_v1`), `SearchableFieldCatalog` |
| **18** | Unified Search API and Request Validation | **VERIFIED** | `UnifiedSearchController` (`POST /api/v1/search`), `UnifiedSearchRequestValidator`, `JobSearchResultDto` |
| **19** | Search Query Normalization and Text Analysis | **VERIFIED** | `DefaultSearchQueryNormalizer`, `NormalizedSearchQuery` |
| **20** | Full-Text Retrieval and Multi-Field Query Engine | **VERIFIED** | `OpenSearchMultiFieldRetrievalEngine`, `OpenSearchMultiFieldQueryBuilder`, `OpenSearchHitResultMapper`, `LocalProjectionSearchEngine` |
| **21** | Query Interpretation, Synonyms, and Typographical Recovery | **VERIFIED** | `DefaultSearchQueryInterpreter`, `InterpretedSearchQuery` |
| **22** | Search Result Pagination, Sorting, and Faceted Filtering | **VERIFIED** | `SearchSortRegistry`, `SearchFilterFieldRegistry`, `SearchFacetRegistry` |
| **23** | Universal Search Orchestration and Result Blending | **VERIFIED** | `DefaultUnifiedSearchExecutionAdapter`, `UniversalResultBlender` |
| **24** | Search Query Planning and Execution Optimization | **VERIFIED** | `DefaultSearchQueryPlanner`, `DomainExecutionPlan` |
| **25** | Relevance Scoring and Ranking Framework | **VERIFIED** | `SearchRelevanceRankingEngine`, `DomainRankingStrategy`, `RankingCandidate`, `ValidatedRelevanceScore`, `SearchRankingProperties` |
| **26** | People and Candidate Relevance Ranking | **VERIFIED** | `CandidateRelevanceRankingStrategy` (`CANDIDATE_QUERY_RELEVANCE_V1`, isolated to `SearchEntityType.CANDIDATE`) |

---

## 2. Verified Job Domain Schema and Mappings

Inspection of `jobs-index-v1.json`, `SearchableFieldCatalog`, `JobSearchProjection` (`search_job_projections`), and `JobSearchResultDto`:

| Logical Field | OpenSearch Mapping Path | Mapping Type & Analyzer/Normalizer | `JobSearchResultDto` Field | Searchability & Ranking Classification |
|---|---|---|---|---|
| `id` | `id` / `sourceId` | `keyword` / `long` | `Long id` | Canonical identity & deterministic tie-breaker (`id ASC`) |
| `title` | `title` / `title.raw` | `text` (`job_title_analyzer`) + `keyword` (`job_keyword_normalizer`) | `String title` | **Verified & Usable** — Primary role match signal |
| `skills` | `attributes.skills` / `attributes.skillsText` | `keyword` (`job_keyword_normalizer`) + `text` (`job_text_analyzer`) | `List<String> skills` | **Verified & Usable** — Required skill alignment signal |
| `department` | `attributes.department` / `.raw` | `text` (`job_title_analyzer`) + `keyword` | `String department` | **Verified & Usable** — Functional department alignment signal |
| `location` | `attributes.location` / `.raw` | `text` (`job_title_analyzer`) + `keyword` | `String location` | **Verified & Usable** — Geographic query alignment signal |
| `workMode` | `attributes.workMode` | `keyword` (`job_keyword_normalizer`) | `String workMode` | **Verified & Usable** — Work-arrangement query alignment (`REMOTE`, `HYBRID`, `ONSITE`) |
| `employmentType` | `attributes.employmentType` | `keyword` (`job_keyword_normalizer`) | `String employmentType` | **Verified & Usable** — Employment-type query alignment (`FULL_TIME`, `CONTRACT`, `PART_TIME`, `INTERNSHIP`) |
| `experienceLevel` | `attributes.experienceLevel` | `keyword` (`job_keyword_normalizer`) | `String experienceLevel` | **Verified & Usable** — Seniority/level query alignment (`ENTRY_LEVEL`, `MID_LEVEL`, `SENIOR`, `LEAD`, `EXECUTIVE`) |
| `description` | `content` | `text` (`job_text_analyzer`) | `String description` | **Verified & Usable** — Indexed in OpenSearch `content^1.0` and populated on DTO in local projection mode |
| `companyName` | `attributes.companyName` / `.raw` | `text` (`job_title_analyzer`) + `keyword` | `String companyName` | **Present — Retrieval/Filter Only** (not boosted post-retrieval to avoid employer desirability/brand bias) |
| `companyId` | `companyId` | `keyword` | `Long companyId` | **Present — Tenant/Filter Metadata Only** |
| `salaryMin` / `salaryMax` / `currency` | `attributes.salaryMin` / `salaryMax` / `currency` | `integer` / `keyword` | `Integer salaryMin`, `salaryMax`, `String currency` | **Present — Filter & Explicit Sort Only** (`salary_desc`, `salary_asc`; not a query relevance signal) |
| `postedAt` | `sourceUpdatedAt` | `date` | `LocalDateTime postedAt` | **Present — Explicit Sort Only** (`date_desc`, `date_asc`) |
| `easyApply` | `attributes.easyApply` | `boolean` | `Boolean easyApply` | **Present — Filter Only** (application convenience is not query relevance) |
| `applicantCount` | `attributes.applicantCount` | `integer` | `Integer applicantCount` | **Present — Explicit Sort Only** (`applicants_desc`; popularity is not query relevance) |
| `status` | `attributes.status` | `keyword` (`job_keyword_normalizer`) | `String status` | **Mandatory Lifecycle Gate** (`ACTIVE` required; `CLOSED`/non-active excluded prior to ranking) |

---

## 3. Missing or Unverified Fields (Documented Honestly)

- **Separate `responsibilities` field**: Does not exist as a standalone column or mapping; job responsibilities are part of `description` (`content`).
- **Separate `educationRequirements` field**: Does not exist in `jobs-index-v1.json`, `JobSearchProjection`, or `JobSearchResultDto`.
- **Commercial / Sponsorship tiers**: No monetized promotion fields exist in the job schema, and commercial boosting is strictly prohibited by Module 27 rules.

