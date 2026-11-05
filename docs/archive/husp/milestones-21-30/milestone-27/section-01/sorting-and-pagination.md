# HUSP Module 27 — Sorting and Pagination Compatibility

**Module:** 27 of 60  
**Phase:** 5 — Enterprise Relevance and Ranking  

---

## 1. Relevance vs. Explicit User-Selected Sorting

The `JOB` domain supports the following canonical sort options in `SearchSortRegistry`:
- `relevance` (`_score DESC, id ASC`) — Default sort; invokes `JobRelevanceRankingStrategy` (`JOB_QUERY_RELEVANCE_V1`).
- `date_desc` (`sourceUpdatedAt DESC, id ASC`) — Newest first; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `date_asc` (`sourceUpdatedAt ASC, id ASC`) — Oldest first; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `salary_desc` (`attributes.salaryMax DESC, id ASC`) — Highest salary first; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `salary_asc` (`attributes.salaryMin ASC, id ASC`) — Lowest salary first; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `title_asc` (`title.raw ASC, id ASC`) — Alphabetical A–Z; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `title_desc` (`title.raw DESC, id ASC`) — Alphabetical Z–A; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `applicants_desc` (`attributes.applicantCount DESC, id ASC`) — Most applicants first; preserved untouched (`EXPLICIT_SORT_PRESERVED`).

---

## 2. Pagination Compatibility and Window Scope

- **Deterministic Tie-Breaking**: When two jobs have identical composite relevance scores, `SearchRelevanceRankingEngine` tie-breaks deterministically by `entityId ASC` (`id ASC`) then `canonicalId ASC` (`job:<id>`), matching OpenSearch's `id ASC` tie-breaker.
- **Truthful Window & Hit Counts**:
  - In Local Projection mode, bounded eligible candidates (up to `domainPlan.getCandidateRetrievalLimit()`, default `250`) are ranked by `JobRelevanceRankingStrategy` before slicing `[page * size, (page + 1) * size]`.
  - In OpenSearch mode, OpenSearch executes multi-field BM25 scoring across the index and returns the requested window `[from, from + size]`, which `JobRelevanceRankingStrategy` refines in-window without altering `total`, `hasMore`, or `countExact`.

