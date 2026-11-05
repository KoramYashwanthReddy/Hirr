# Module 23 — Prerequisite and Repository Audit

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Executive Summary

This prerequisite audit inspects the actual HirrApp repository and verified implementation evidence from Modules 01–22 prior to implementing **Module 23 — Universal Search Orchestration and Result Blending**.

---

## 2. Verified Search Domains & Retrieval Implementations

| Canonical Entity Type | Registry Status (`SearchEntityRegistry`) | OpenSearch Read Alias (`CanonicalIndexRegistry`) | OpenSearch Retrieval (`OpenSearchMultiFieldRetrievalEngine`) | Local Projection Retrieval (`SearchService`) | Authorization & Tenant Requirements |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `JOB` (`job`) | Active (v1) | `hirrapp_jobs_read` | Supported | Supported (`JobSearchProjectionRepository`) | Public (`visibility=PUBLIC`, `status=active`) |
| `COMPANY` (`company`) | Active (v1) | `hirrapp_companies_read` | Supported | Supported (`CompanySearchProjectionRepository`) | Public (`visibility=PUBLIC`, `status=active`) |
| `CANDIDATE` (`candidate`) | Active (v1) | `hirrapp_candidates_read` | Supported | Supported (`CandidateSearchProjectionRepository`) | Requires `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, or `ADMIN` (`searchable=true`, `publicProfile=true`) |
| `DOCUMENT` (`document`) | Active (v1) | `hirrapp_documents_read` | Supported | Not supported in local projection mode | Requires `RECRUITER`/`ADMIN` + trusted server-side `companyId` (`isActive=true`) |
| `RECRUITMENT_CONTENT` (`content`) | Registered (v1) | None (`IndexFamily` unprovisioned) | Unsupported (`SKIPPED_UNSUPPORTED` / `503`) | Unsupported | Unprovisioned |

---

## 3. Audit Findings on Universal Orchestration (Modules 18–22)

1. **Domain Execution Isolation & Partial Failure Handling:**
   - Previously, `DefaultUnifiedSearchExecutionAdapter` failed the entire `POST /api/v1/search` request whenever any single domain in a multi-domain request failed or was unavailable (`throw new SearchExecutionUnavailableException(...)`).
   - Module 23 requires **partial-failure isolation**: when multiple domains are requested and at least one domain succeeds (`SUCCESS` or `SUCCESS_EMPTY`) while another domain fails (`FAILED` or `TIMED_OUT`), the orchestrator must return `SearchExecutionStatus.PARTIAL_SUCCESS` (`partialResults = true`) with per-domain `DomainExecutionSummary` (`domainOutcomes`) while throwing `503 SEARCH_EXECUTION_UNAVAILABLE` if **all** requested domains fail or are unavailable.
2. **Result Normalization & Cross-Domain Blending:**
   - Previously, `UnifiedSearchResponse` returned only per-category lists (`categories.jobs`, `categories.companies`, `categories.candidates`, `categories.documents`) without a normalized cross-domain result representation (`UniversalSearchHitDto`) or a deterministic blended sequence (`blendedResults`).
   - Because BM25 scores across separate OpenSearch index families (`hirrapp_jobs_v1`, `hirrapp_companies_v1`, `hirrapp_candidates_v1`, `hirrapp_documents_v1`) have independent term/document frequency distributions, raw cross-index BM25 scores are **not** directly comparable.
   - Therefore, Module 23 implements a **Deterministic Rank-Priority Interleaving & Sort-Aware Blending Strategy**:
     - When `sort = relevance` (or a domain-specific sort): within each domain, items are ordered by the domain's validated deterministic sort (`_score DESC, id ASC`). Across domains, items are interleaved by **0-based intra-domain rank** (`domainRank = 0, 1, 2, ...`), breaking ties by **Canonical Domain Priority** (`JOB (1) -> COMPANY (2) -> CANDIDATE (3) -> DOCUMENT (4)`) and then by **Canonical Document ID (`entityType:sourceId` ASC)**.
     - When `sort` is a shared cross-domain comparable field (`title_asc`, `title_desc`, `date_desc`, `date_asc`), blended items are ordered by that shared normalized attribute (`title` or `timestamp`), with tie-breakers `domainPriority ASC` and `canonicalDocumentId ASC`.
3. **Identity-Based Deduplication:**
   - Every domain item has a canonical composite identifier `SearchDocumentId.format(entityType, id)` (`job:501`, `company:10`, `candidate:10`, `document:42`).
   - Deduplication in `UniversalResultBlender` occurs **strictly** when two items share the exact same canonical composite key (`entityType` + `entityId`). Distinct entities with identical titles (e.g., two different jobs titled `"Software Engineer"` with IDs `job:901` and `job:902`, or a company and a job with the same name) are **never** deduplicated.
4. **Facet & Count Semantics Across Domains:**
   - `totalCount` is the sum of matching counts across successfully executed domains, while `blendedResultCount` is the exact count of deduplicated items in `blendedResults` for the current page.
   - Facets are preserved per-domain inside `categories.<domain>.facets`, and top-level `UnifiedSearchResponse.facets` only exposes facets when a single domain contributed or keys are scoped without conflating incompatible domain schemas.

---

## 4. Implementation Plan for Module 23

1. Create `com.hyrrapp.search.orchestration`:
   - `DomainExecutionState` (`SUCCESS`, `SUCCESS_EMPTY`, `FAILED`, `SKIPPED_UNSUPPORTED`, `SKIPPED_UNAUTHORIZED`, `TIMED_OUT`)
   - `DomainExecutionSummary` (`entityType`, `state`, `totalMatched`, `returnedCount`, `durationMs`, `diagnosticMessage`)
   - `UniversalSearchHitDto` (`canonicalId`, `entityType`, `entityId`, `title`, `subtitle`, `summary`, `location`, `navigationPath`, `domainRank`, `domainPriority`, `rawScore`, `timestamp`, `metadata`)
   - `UniversalResultNormalizer` (maps `JobSearchResultDto`, `CompanySearchResultDto`, `CandidateSearchResultDto`, `DocumentSearchResultDto` into `UniversalSearchHitDto` with HTML/script tag neutralization on display strings)
   - `UniversalResultBlender` (performs identity-based deduplication on `canonicalId` and deterministic rank-priority or shared-sort blending)
   - `UniversalSearchOrchestrator` (coordinates domain eligibility, per-domain bounded execution, partial-failure isolation, result normalization, blending, and truthful metadata construction)
2. Update `SearchExecutionStatus` (`SUCCESS`, `PARTIAL_SUCCESS`, `ENGINE_UNAVAILABLE`) and `UnifiedSearchResponse` (`partialResults`, `blendedResultCount`, `blendedResults`, `domainOutcomes`).
3. Delegate `DefaultUnifiedSearchExecutionAdapter` to `UniversalSearchOrchestrator`.
4. Implement unit and `@SpringBootTest` MockMvc integration tests in `com.hyrrapp.search.orchestration` and produce all 12 required Module 23 documentation files under `docs/husp/module-23/`.

