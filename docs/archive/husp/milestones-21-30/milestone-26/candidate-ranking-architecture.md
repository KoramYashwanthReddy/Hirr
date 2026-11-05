# HUSP Module 26 — Candidate Ranking Architecture

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Architecture & Pipeline Integration

`CandidateRelevanceRankingStrategy` (`com.hyrrapp.search.ranking.candidate`) plugs into Module 25's `SearchRelevanceRankingEngine` via the `DomainRankingStrategy` extension interface for `SearchEntityType.CANDIDATE`:

```
POST /api/v1/search (entityTypes includes "candidate")
  └─> UnifiedSearchRequestValidator (RBAC: Recruiter/CompanyAdmin/Admin required)
        └─> SearchQueryNormalizer & SearchQueryInterpreter
              └─> SearchQueryPlanner (DomainExecutionPlan for CANDIDATE)
                    └─> DefaultUnifiedSearchExecutionAdapter
                          ├─> Retrieval (OpenSearch hirrapp_candidates_read or LocalProjectionSearchEngine)
                          │     [Enforces visibility == PUBLIC, searchable == true, publicProfile == true]
                          ├─> SearchRelevanceRankingEngine.rankDomainItems(CANDIDATE, rawItems, criteria)
                          │     ├─> Candidate identity & score validation (ValidatedRelevanceScore)
                          │     ├─> Explicit sort guard (if experience_desc/title_asc -> EXPLICIT_SORT_PRESERVED)
                          │     ├─> CandidateRelevanceRankingStrategy (POLICY_ID = "CANDIDATE_QUERY_RELEVANCE_V1")
                          │     └─> Deterministic relevance ordering & tie-breaking (score DESC, id ASC, canonicalId ASC)
                          └─> UniversalResultBlender (per-domain rank interleaving)
```

---

## 2. Core Components (`com.hyrrapp.search.ranking.candidate`)

1. **`CandidateRelevanceRankingStrategy`**:
   - `@Component` implementing `DomainRankingStrategy` exclusively for `SearchEntityType.CANDIDATE` (`policyId = "CANDIDATE_QUERY_RELEVANCE_V1"`).
   - Evaluates query-to-candidate relevance across `score`, `skills`, `headline`, and `location` without touching `JOB`, `COMPANY`, or `DOCUMENT` domains.
2. **`CandidateRankingSignal`**:
   - Enumerates the 4 approved candidate ranking signals and explicitly defines `PROHIBITED_RANKING_ATTRIBUTES` (`fullName`, `avatarUrl`, `userId`, `currentCompany`, and demographic/protected attributes).
3. **`CandidateMatchQualityTier`**:
   - Classifies candidate query alignment into `STRONG_MATCH`, `PARTIAL_MATCH`, `WEAK_OR_BROAD_MATCH`, and `MISSING_OR_UNUSABLE_MATCH`.
4. **`CandidateScoreBreakdown`**:
   - Immutable, privacy-safe breakdown of numeric signal contributions and match counts.

