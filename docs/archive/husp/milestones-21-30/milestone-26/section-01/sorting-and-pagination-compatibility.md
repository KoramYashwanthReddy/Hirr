# HUSP Module 26 — Sorting and Pagination Compatibility

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Explicit User-Selected Sorting Precedence

The `CANDIDATE` domain supports the following canonical sort options in `SearchSortRegistry`:
- `relevance` (`_score DESC, id ASC`) — Default relevance sort; activates `CandidateRelevanceRankingStrategy` (`CANDIDATE_QUERY_RELEVANCE_V1`).
- `experience_desc` (`attributes.experienceYears DESC, id ASC`) — Explicit sort; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `experience_asc` (`attributes.experienceYears ASC, id ASC`) — Explicit sort; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `title_asc` (`title.raw ASC, id ASC`) — Explicit alphabetical sort; preserved untouched (`EXPLICIT_SORT_PRESERVED`).
- `title_desc` (`title.raw DESC, id ASC`) — Explicit alphabetical sort; preserved untouched (`EXPLICIT_SORT_PRESERVED`).

Whenever `sortOption.isRelevanceSort()` is `false`, `SearchRelevanceRankingEngine` bypasses `CandidateRelevanceRankingStrategy` reordering and preserves the explicit sort order while still sanitizing any invalid scores.

---

## 2. Pagination Compatibility and Honest Scope

- **Local Projection Mode**: All eligible candidates within the bounded scan limit (`domainPlan.getCandidateRetrievalLimit()`, default `250`) are ranked by `CandidateRelevanceRankingStrategy` prior to slicing `[page * size, (page + 1) * size]`.
- **OpenSearch Mode**: OpenSearch executes multi-field BM25 retrieval + `id ASC` tie-breaking for the requested page window `[from, from + size]`, and `CandidateRelevanceRankingStrategy` refines the ordering of that retrieved candidate window. Total hit counts (`total`), `hasMore`, and `countExact` remain 100% truthful to the underlying retrieval response.

