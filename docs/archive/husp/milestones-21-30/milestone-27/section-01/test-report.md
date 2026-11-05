# HUSP Module 27 — Test and Verification Report

**Module:** 27 of 60  
**Phase:** 5 — Enterprise Relevance and Ranking  

---

## 1. Executed Command & Build Summary

- **Command**: `.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml`
- **Exit Status**: `0` (`BUILD SUCCESS`)
- **Total Search Service Tests Run**: `338` (`0` failures, `0` errors, `0` skipped)
- **Total Workspace Tests**: `472` (`338` in `hyrrapp-search-service`, `91` in `hyrrapp-common`, `43` in `hyrrapp-jobs-service`)

---

## 2. Module 27 Automated Test Suites

1. **`JobRelevanceRankingStrategyTest` (5 unit tests)**:
   - `selectsJobStrategyOnlyForJobDomainAndPreservesOtherDomainStrategies`: Verifies `JobRelevanceRankingStrategy` (`JOB_QUERY_RELEVANCE_V1`) is selected exclusively for `SearchEntityType.JOB`, `CandidateRelevanceRankingStrategy` (`CANDIDATE_QUERY_RELEVANCE_V1`) remains active for `CANDIDATE`, and `COMPANY`/`DOCUMENT` remain on `BASELINE_RETRIEVAL_SCORE_V1`.
   - `evaluatesDocumentedJobCompositeScoreAndClassifiesMatchTiers`: Verifies composite score calculation across `title` (`+2.50` phrase / `+1.00` token up to `+2.00`), `skills` (`+1.50` primary / `+0.75` synonym up to `+4.50`), contextual alignment (`+0.75` department + `+0.50` workMode/location up to `+1.25`), and `description` (`+0.50`), plus match tier classification (`STRONG_QUERY_MATCH`, `PARTIAL_QUERY_MATCH`, `WEAK_OR_BROAD_MATCH`).
   - `handlesMissingFieldsInvalidScoresAndNonActiveLifecycleSafely`: Verifies null `title`/`skills`/`department`/`location`/`description`, `null`/`NaN` retrieval scores, and `CLOSED` job status (`compositeScore = null`, `MISSING_OR_UNUSABLE_SCORE`).
   - `preservesExplicitJobSortOrderWithoutRelevanceOverride`: Verifies `date_desc` explicit sort is preserved (`EXPLICIT_SORT_PRESERVED`) without relevance override.
   - `confirmsCommercialAndNonRelevanceFieldsNeverInfluenceJobScore`: Verifies `salaryMin`/`salaryMax`, `companyName`/`companyId`, `easyApply`, `applicantCount`, `postedAt`, and prohibited commercial/privacy signals have zero effect on `compositeScore`.

2. **`JobRelevanceRankingApiIntegrationTest` (2 `@SpringBootTest` MockMvc tests)**:
   - `ordersStrongJobMatchesFirstTieBreaksDeterministicallyAndExcludesClosedJobs`: Verifies `POST /api/v1/search` with `entityTypes: ["job"]` and `sort: "relevance"` orders strong title+skill matches first, tie-breaks equal composite scores by `id ASC` (`7001`, `7002`, `7003`), and excludes `CLOSED` jobs (`7004`).
   - `preservesExplicitNewestFirstSortOrderWithoutRelevanceOverride`: Verifies `POST /api/v1/search` with `sort: "date_desc"` orders jobs newest-first (`7003`, `7001`, `7002`).

