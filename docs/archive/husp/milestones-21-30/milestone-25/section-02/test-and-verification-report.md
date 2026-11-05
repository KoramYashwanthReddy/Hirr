# HUSP Module 25 — Test and Verification Report

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Executed Command & Build Summary

- **Command**: `.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml`
- **Exit Code**: `0` (`BUILD SUCCESS`)
- **Total Search Service Tests Run**: `321` (`0` failures, `0` errors, `0` skipped)
- **Total Workspace Tests Run**: `455` (`321` in `hyrrapp-search-service`, `91` in `hyrrapp-common`, `43` in `hyrrapp-jobs-service`)

---

## 2. Module 25 Automated Test Suites

1. **`SearchRelevanceRankingEngineTest` (10 unit tests)**:
   - `evaluatesValidatedRelevanceScoreStatesAccurately`: Verifies `VALID`, `CLAMPED_UPPER_BOUND`, `MISSING`, `INVALID_NON_FINITE` (`NaN`, `+Infinity`, `-Infinity`), and `INVALID_NEGATIVE` states and confirms `sanitizedScore` is `null` (never fabricated) for missing/invalid scores.
   - `handlesNullAndEmptyCandidateCollectionsSafely`: Verifies null and empty candidate lists return empty `RankedDomainResult` and zeroed diagnostics.
   - `skipsNullAndMalformedCandidateIdentitiesSafely`: Verifies null items and candidates with `id == null` or `id <= 0` are safely skipped and counted in `skippedMalformedCandidateCount`.
   - `ordersValidScoresFirstAndPreservesRetrievalOrderForInvalidScoresWithoutFabrication`: Verifies valid scores are ordered descending, missing/invalid scores are placed after valid scores in `retrievalOrderIndex ASC` order, and invalid scores are sanitized to `null`.
   - `producesDeterministicOrderingAcrossRepeatedRuns`: Verifies 10 repeated executions on identical inputs produce identical ordering.
   - `breaksEqualScoreTiesDeterministicallyByEntityIdAscending`: Verifies equal valid scores tie-break deterministically by `entityId ASC`.
   - `preservesExplicitUserSelectedSortOrderWithoutRelevanceReordering`: Verifies explicit sorts (`salary_desc`) preserve their explicit sort ordering (`EXPLICIT_SORT_PRESERVED`) without being overridden by relevance scores.
   - `executesRegisteredDomainRankingStrategyAndLeavesOtherDomainsOnBaseline`: Verifies custom `DomainRankingStrategy` registration and execution on `JOB` while `DOCUMENT` remains on `BASELINE_RETRIEVAL_SCORE_V1`.
   - `fallsBackSafelyWhenDomainStrategyThrowsOrReturnsMismatchedCount`: Verifies automatic fallback to `BASELINE_RETRIEVAL_SCORE_V1` when a domain strategy throws an exception (`fallbackApplied = true`, `fallbackReason = "STRATEGY_EXECUTION_EXCEPTION"`).
   - `validatesSearchRankingPropertiesBounds`: Verifies startup configuration validation (`validateConfiguration()`).

2. **`SearchRelevanceRankingApiIntegrationTest` (2 `@SpringBootTest` MockMvc tests)**:
   - `defaultRelevanceSortOrdersHigherScoreFirstAndTieBreaksDeterministically`: Verifies `POST /api/v1/search` with `sort: "relevance"` orders higher-scoring jobs first and tie-breaks equal scores by `id ASC` (`3001`, `3002`, `3003`).
   - `explicitSalaryDescSortIsPreservedWithoutRelevanceOverride`: Verifies `POST /api/v1/search` with `sort: "salary_desc"` preserves salary order (`3003`, `3001`, `3002`) even when job `3003` has the lowest relevance score.

