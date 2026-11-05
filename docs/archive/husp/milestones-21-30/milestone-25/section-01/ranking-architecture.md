# HUSP Module 25 — Relevance Scoring and Ranking Architecture

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Architectural Placement in the HUSP Pipeline

The **HUSP Relevance Scoring and Ranking Framework** (`com.hyrrapp.search.ranking`) sits between candidate retrieval (`OpenSearchMultiFieldRetrievalEngine` / local PostgreSQL projection fallback) and universal result blending (`UniversalResultBlender`):

```
POST /api/v1/search
  └─> UnifiedSearchRequestValidator (Module 18/22: AuthZ, filters, sort, facets)
        └─> SearchQueryNormalizer (Module 19)
              └─> SearchQueryInterpreter (Module 21: Synonyms & Typo candidates)
                    └─> SearchQueryPlanner (Module 24: Execution Strategy & DomainExecutionPlan)
                          └─> DefaultUnifiedSearchExecutionAdapter (Module 23/24/25)
                                ├─> Per-Domain Retrieval (Module 20/22: OpenSearch or Local Projection)
                                ├─> SearchRelevanceRankingEngine (Module 25: Score Validation, Strategy Extension & Deterministic Ranking)
                                └─> UniversalResultBlender (Module 23/25: Cross-Domain Deduplication & Rank-Priority Interleaving)
```

---

## 2. Core Components

1. **`SearchRankingProperties`**:
   - Governed `@ConfigurationProperties(prefix = "hyrrapp.search.ranking")` validated via `@PostConstruct`.
   - Defines `enabled = true`, `defaultPolicyId = "BASELINE_RETRIEVAL_SCORE_V1"`, `maxBoundedScore = 10000.0`, `preserveExplicitSortOrder = true`, and `fallbackToRetrievalOrderOnStrategyFailure = true`.
2. **`ScoreValidityState` & `ValidatedRelevanceScore`**:
   - Classifies every incoming retrieval score into `VALID`, `CLAMPED`, `MISSING`, `INVALID_NON_FINITE`, or `INVALID_NEGATIVE`.
   - Never fabricates numeric relevance scores for missing or invalid inputs (`sanitizedScore` remains `null`).
3. **`RankingCandidate<T>`**:
   - Canonical immutable wrapper around a retrieved domain item (`JobSearchResultDto`, `CompanySearchResultDto`, `CandidateSearchResultDto`, `DocumentSearchResultDto`) containing `canonicalId`, `entityType`, `entityId`, `retrievalOrderIndex`, `validatedScore`, `effectiveRankScore`, and `appliedPolicyId`.
4. **`DomainRankingStrategy`**:
   - Extension interface allowing later domain-specific ranking modules (Modules 26–28) to score candidates for a specific `SearchEntityType`.
5. **`SearchRelevanceRankingEngine`**:
   - Executes candidate validation, score sanitization, explicit sort preservation, optional `DomainRankingStrategy` invocation with exception-safe fallback, and deterministic tie-broken ordering.
6. **`RankedDomainResult<T>` & `RankingExecutionDiagnosticsDto`**:
   - Encapsulates ranked domain items, canonical `RankingCandidate<T>` entries, and structured diagnostics (`policyId`, `explicitSortPreserved`, `validScoreCount`, `missingOrInvalidScoreCount`, `skippedMalformedCandidateCount`, `fallbackApplied`, `fallbackReason`, `durationMs`).

