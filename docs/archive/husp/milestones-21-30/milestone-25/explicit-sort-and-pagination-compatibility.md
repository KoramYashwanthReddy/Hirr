# HUSP Module 25 — Explicit Sort and Pagination Compatibility

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Explicit User-Selected Sorting Precedence

When a caller specifies an explicit non-relevance sort (`date_desc`, `date_asc`, `salary_desc`, `salary_asc`, `title_asc`, `title_desc`, `applicants_desc`, `active_jobs_desc`, `experience_desc`, `experience_asc`):
- `SearchSortOption.isRelevanceSort()` is `false` (`openSearchFieldPath != "_score"`).
- `SearchRelevanceRankingEngine.rankDomainItems(...)` detects `isExplicitNonRelevanceSort(criteria) == true` and `rankingProperties.isPreserveExplicitSortOrder() == true`.
- The engine still validates candidate identities and sanitizes any raw scores (converting `NaN`/`Infinity`/negative values to `null`), but **preserves the exact explicit sort order** without re-sorting by relevance score.
- Diagnostics record `policyId = "EXPLICIT_SORT_PRESERVED"` and `explicitSortPreserved = true`.

---

## 2. Pagination Stability

- Both OpenSearch retrieval (`OpenSearchSortStageBuilder`, Module 22) and `SearchRelevanceRankingEngine` (Module 25) use the identical deterministic tie-breaker (`id ASC`) whenever primary sort values or relevance scores are equal.
- Consequently, adjacent pages (`page = 0`, `page = 1`, ...) never suffer from non-deterministic boundary drift when documents share identical scores.

