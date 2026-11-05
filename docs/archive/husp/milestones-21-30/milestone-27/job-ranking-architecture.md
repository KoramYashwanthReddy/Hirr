# HUSP Module 27 — Job Ranking Architecture

**Module:** 27 of 60  
**Phase:** 5 — Enterprise Relevance and Ranking  

---

## 1. Strategy Design & Integration with Module 25

`JobRelevanceRankingStrategy` (`com.hyrrapp.search.ranking.job`) implements Module 25's `DomainRankingStrategy` exclusively for `SearchEntityType.JOB`:

```
POST /api/v1/search (entityTypes includes "job")
  └─> UnifiedSearchRequestValidator
        └─> SearchQueryNormalizer & SearchQueryInterpreter
              └─> SearchQueryPlanner (DomainExecutionPlan for JOB)
                    └─> DefaultUnifiedSearchExecutionAdapter
                          ├─> Retrieval (OpenSearch hirrapp_jobs_read or LocalProjectionSearchEngine)
                          │     [Enforces visibility == PUBLIC, status == ACTIVE]
                          ├─> SearchRelevanceRankingEngine.rankDomainItems(JOB, rawItems, criteria)
                          │     ├─> Candidate identity & score validation (ValidatedRelevanceScore)
                          │     ├─> Explicit sort guard (date_desc, salary_desc, etc. -> EXPLICIT_SORT_PRESERVED)
                          │     ├─> JobRelevanceRankingStrategy (POLICY_ID = "JOB_QUERY_RELEVANCE_V1")
                          │     └─> Deterministic relevance ordering & tie-breaking (score DESC, id ASC, canonicalId ASC)
                          └─> UniversalResultBlender (per-domain rank interleaving)
```

---

## 2. Error Handling and Safe Fallback Behavior

- `JobRelevanceRankingStrategy` is registered automatically via Spring dependency injection (`List<DomainRankingStrategy>` in `SearchRelevanceRankingEngine`).
- If `JobRelevanceRankingStrategy` encounters null/malformed fields, missing optional fields, or non-finite scores, it handles them safely without throwing exceptions.
- If any unexpected runtime exception occurs inside a `DomainRankingStrategy`, `SearchRelevanceRankingEngine` catches the exception, records `fallbackApplied = true` (`fallbackReason = "STRATEGY_EXECUTION_EXCEPTION"`), and falls back safely to `BASELINE_RETRIEVAL_SCORE_V1`.
- Domain isolation is strict: `CANDIDATE` continues to use `CandidateRelevanceRankingStrategy` (`CANDIDATE_QUERY_RELEVANCE_V1`), while `COMPANY` and `DOCUMENT` remain on `BASELINE_RETRIEVAL_SCORE_V1`.

