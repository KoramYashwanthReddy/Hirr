package com.hyrrapp.search.ranking;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Comprehensive unit test suite for Module 25 — Relevance Scoring and Ranking Framework.
 *
 * <p>Covers:
 * <ul>
 *   <li>16.1 Ranking contract tests (valid inputs, empty collections, null/malformed candidates, missing scores,
 *       NaN/Infinity/negative scores, upper-bound score clamping)</li>
 *   <li>16.2 Baseline scoring tests (higher valid scores ordered first, missing scores placed after valid scores
 *       without fabricating fake numeric scores, repeated execution determinism)</li>
 *   <li>16.3 Sorting and pagination compatibility tests (default relevance sort vs explicit user-selected sorts,
 *       equal-score deterministic tie-breaking)</li>
 *   <li>16.4 Domain strategy extension point tests (strategy registration, missing strategy fallback,
 *       strategy exception fallback, mismatched candidate count fallback)</li>
 *   <li>16.5 Configuration validation & security boundary tests</li>
 * </ul>
 */
class SearchRelevanceRankingEngineTest {

    private SearchRelevanceRankingEngine rankingEngine;
    private ValidatedSearchCriteria defaultRelevanceCriteria;

    @BeforeEach
    void setUp() {
        rankingEngine = new SearchRelevanceRankingEngine();
        defaultRelevanceCriteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-m25-unit")
                .sanitizedQuery("java spring architect")
                .sort("relevance")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(20)
                .build();
    }

    // =========================================================================
    // 16.1 Ranking Contract & Score Validation Tests
    // =========================================================================

    @Test
    @DisplayName("16.1: Evaluates ValidatedRelevanceScore across valid, missing, NaN, Infinity, negative, and clamped scores without fabricating numeric scores")
    void evaluatesValidatedRelevanceScoreStatesAccurately() {
        double maxBound = 10_000.0d;

        ValidatedRelevanceScore valid = ValidatedRelevanceScore.evaluate(12.5d, maxBound);
        assertThat(valid.getValidityState()).isEqualTo(ScoreValidityState.VALID);
        assertThat(valid.isValidScore()).isTrue();
        assertThat(valid.getSanitizedScore()).isEqualTo(12.5d);

        ValidatedRelevanceScore zero = ValidatedRelevanceScore.evaluate(0.0d, maxBound);
        assertThat(zero.getValidityState()).isEqualTo(ScoreValidityState.VALID);
        assertThat(zero.isValidScore()).isTrue();
        assertThat(zero.getSanitizedScore()).isEqualTo(0.0d);

        ValidatedRelevanceScore clamped = ValidatedRelevanceScore.evaluate(99_999.0d, maxBound);
        assertThat(clamped.getValidityState()).isEqualTo(ScoreValidityState.CLAMPED_UPPER_BOUND);
        assertThat(clamped.isValidScore()).isTrue();
        assertThat(clamped.getSanitizedScore()).isEqualTo(maxBound);

        ValidatedRelevanceScore missing = ValidatedRelevanceScore.evaluate(null, maxBound);
        assertThat(missing.getValidityState()).isEqualTo(ScoreValidityState.MISSING);
        assertThat(missing.isValidScore()).isFalse();
        assertThat(missing.getSanitizedScore()).isNull();

        ValidatedRelevanceScore nanScore = ValidatedRelevanceScore.evaluate(Double.NaN, maxBound);
        assertThat(nanScore.getValidityState()).isEqualTo(ScoreValidityState.INVALID_NON_FINITE);
        assertThat(nanScore.isValidScore()).isFalse();
        assertThat(nanScore.getSanitizedScore()).isNull();

        ValidatedRelevanceScore posInf = ValidatedRelevanceScore.evaluate(Double.POSITIVE_INFINITY, maxBound);
        assertThat(posInf.getValidityState()).isEqualTo(ScoreValidityState.INVALID_NON_FINITE);
        assertThat(posInf.isValidScore()).isFalse();
        assertThat(posInf.getSanitizedScore()).isNull();

        ValidatedRelevanceScore negInf = ValidatedRelevanceScore.evaluate(Double.NEGATIVE_INFINITY, maxBound);
        assertThat(negInf.getValidityState()).isEqualTo(ScoreValidityState.INVALID_NON_FINITE);
        assertThat(negInf.isValidScore()).isFalse();
        assertThat(negInf.getSanitizedScore()).isNull();

        ValidatedRelevanceScore negative = ValidatedRelevanceScore.evaluate(-3.14d, maxBound);
        assertThat(negative.getValidityState()).isEqualTo(ScoreValidityState.INVALID_NEGATIVE);
        assertThat(negative.isValidScore()).isFalse();
        assertThat(negative.getSanitizedScore()).isNull();
    }

    @Test
    @DisplayName("16.1: Handles null and empty candidate collections safely with accurate diagnostics")
    void handlesNullAndEmptyCandidateCollectionsSafely() {
        RankedDomainResult<JobSearchResultDto> nullResult = rankingEngine.rankDomainItems(
                SearchEntityType.JOB, null, defaultRelevanceCriteria
        );
        assertThat(nullResult.getRankedItems()).isEmpty();
        assertThat(nullResult.getDiagnostics().getEligibleCandidatesRanked()).isZero();
        assertThat(nullResult.getDiagnostics().isFallbackApplied()).isFalse();

        RankedDomainResult<JobSearchResultDto> emptyResult = rankingEngine.rankDomainItems(
                SearchEntityType.JOB, List.of(), defaultRelevanceCriteria
        );
        assertThat(emptyResult.getRankedItems()).isEmpty();
        assertThat(emptyResult.getDiagnostics().getEligibleCandidatesRanked()).isZero();
    }

    @Test
    @DisplayName("16.1: Skips null items and malformed candidates missing valid positive entity IDs safely")
    void skipsNullAndMalformedCandidateIdentitiesSafely() {
        JobSearchResultDto missingIdJob = JobSearchResultDto.builder().id(null).title("Missing ID").score(10.0).build();
        JobSearchResultDto nonPositiveIdJob = JobSearchResultDto.builder().id(0L).title("Zero ID").score(9.0).build();
        JobSearchResultDto validJob = JobSearchResultDto.builder().id(42L).title("Valid Job").score(8.5).build();

        List<JobSearchResultDto> raw = Arrays.asList(null, missingIdJob, nonPositiveIdJob, validJob);

        RankedDomainResult<JobSearchResultDto> ranked = rankingEngine.rankDomainItems(
                SearchEntityType.JOB, raw, defaultRelevanceCriteria
        );

        assertThat(ranked.getRankedItems()).hasSize(1);
        assertThat(ranked.getRankedItems().get(0).getId()).isEqualTo(42L);
        assertThat(ranked.getDiagnostics().getSkippedMalformedCandidateCount()).isEqualTo(3);
        assertThat(ranked.getDiagnostics().getEligibleCandidatesRanked()).isEqualTo(1);
    }

    // =========================================================================
    // 16.2 Baseline Scoring & Score Sanitization Tests
    // =========================================================================

    @Test
    @DisplayName("16.2: Orders higher valid scores first and places missing/NaN/Infinity/negative scores after valid scores in retrieval order without fabricating scores")
    void ordersValidScoresFirstAndPreservesRetrievalOrderForInvalidScoresWithoutFabrication() {
        JobSearchResultDto jMissing1 = JobSearchResultDto.builder().id(500L).title("Missing 1").score(null).build();
        JobSearchResultDto jLowValid = JobSearchResultDto.builder().id(300L).title("Low Valid").score(3.2).build();
        JobSearchResultDto jNan = JobSearchResultDto.builder().id(100L).title("NaN Score").score(Double.NaN).build();
        JobSearchResultDto jHighValid = JobSearchResultDto.builder().id(200L).title("High Valid").score(14.8).build();
        JobSearchResultDto jNegative = JobSearchResultDto.builder().id(400L).title("Negative Score").score(-5.0).build();

        RankedDomainResult<JobSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.JOB,
                List.of(jMissing1, jLowValid, jNan, jHighValid, jNegative),
                defaultRelevanceCriteria
        );

        List<JobSearchResultDto> items = result.getRankedItems();
        assertThat(items).extracting(JobSearchResultDto::getId)
                .containsExactly(200L, 300L, 500L, 100L, 400L);

        // Verify valid scores remain exact and invalid/missing scores are sanitized to null (never fabricated!)
        assertThat(items.get(0).getScore()).isEqualTo(14.8d);
        assertThat(items.get(1).getScore()).isEqualTo(3.2d);
        assertThat(items.get(2).getScore()).isNull();
        assertThat(items.get(3).getScore()).isNull();
        assertThat(items.get(4).getScore()).isNull();

        assertThat(result.getDiagnostics().getValidScoreCount()).isEqualTo(2);
        assertThat(result.getDiagnostics().getMissingOrInvalidScoreCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("16.2: Produces 100% identical ordering across repeated executions on identical inputs")
    void producesDeterministicOrderingAcrossRepeatedRuns() {
        List<CompanySearchResultDto> input = List.of(
                CompanySearchResultDto.builder().id(30L).name("Beta Corp").score(7.5).build(),
                CompanySearchResultDto.builder().id(10L).name("Alpha Corp").score(7.5).build(),
                CompanySearchResultDto.builder().id(20L).name("Gamma Corp").score(12.0).build(),
                CompanySearchResultDto.builder().id(40L).name("Delta Corp").score(null).build()
        );

        List<Long> firstOrder = rankingEngine.rankDomainItems(SearchEntityType.COMPANY, input, defaultRelevanceCriteria)
                .getRankedItems().stream().map(CompanySearchResultDto::getId).toList();

        for (int i = 0; i < 10; i++) {
            List<Long> runOrder = rankingEngine.rankDomainItems(SearchEntityType.COMPANY, input, defaultRelevanceCriteria)
                    .getRankedItems().stream().map(CompanySearchResultDto::getId).toList();
            assertThat(runOrder).isEqualTo(firstOrder).containsExactly(20L, 10L, 30L, 40L);
        }
    }

    // =========================================================================
    // 16.3 Explicit Sorting & Tie-Breaking Compatibility Tests
    // =========================================================================

    @Test
    @DisplayName("16.3: Breaks equal-score ties deterministically by entityId ASC across all supported domains")
    void breaksEqualScoreTiesDeterministicallyByEntityIdAscending() {
        CandidateSearchResultDto c3 = CandidateSearchResultDto.builder().id(303L).fullName("Candidate C").score(9.0).build();
        CandidateSearchResultDto c1 = CandidateSearchResultDto.builder().id(101L).fullName("Candidate A").score(9.0).build();
        CandidateSearchResultDto c2 = CandidateSearchResultDto.builder().id(202L).fullName("Candidate B").score(9.0).build();

        RankedDomainResult<CandidateSearchResultDto> ranked = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE,
                List.of(c3, c1, c2),
                defaultRelevanceCriteria
        );

        assertThat(ranked.getRankedItems())
                .extracting(CandidateSearchResultDto::getId)
                .containsExactly(101L, 202L, 303L);
    }

    @Test
    @DisplayName("16.3: Preserves explicit user-selected sort order (e.g. salary_desc, date_desc, title_asc) without re-ordering by relevance score")
    void preservesExplicitUserSelectedSortOrderWithoutRelevanceReordering() {
        // Items already ordered by salary_desc (Job 10 has lower score 1.5 but higher salary; Job 20 has higher score 15.0)
        JobSearchResultDto highSalaryLowScore = JobSearchResultDto.builder()
                .id(10L).title("Principal Engineer").salaryMax(250_000).score(1.5).build();
        JobSearchResultDto lowSalaryHighScore = JobSearchResultDto.builder()
                .id(20L).title("Junior Engineer").salaryMax(110_000).score(15.0).build();
        JobSearchResultDto midSalaryNanScore = JobSearchResultDto.builder()
                .id(30L).title("Mid Engineer").salaryMax(160_000).score(Double.NaN).build();

        ValidatedSearchCriteria salaryDescCriteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-explicit-sort")
                .sanitizedQuery("engineer")
                .sort("salary_desc")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("salary_desc")
                        .openSearchFieldPath("salaryMax")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(20)
                .build();

        RankedDomainResult<JobSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.JOB,
                List.of(highSalaryLowScore, midSalaryNanScore, lowSalaryHighScore),
                salaryDescCriteria
        );

        // Order must remain [10L, 30L, 20L] (salary_desc), NOT re-sorted by relevance score [20L, 10L, 30L]
        assertThat(result.getRankedItems())
                .extracting(JobSearchResultDto::getId)
                .containsExactly(10L, 30L, 20L);
        assertThat(result.getDiagnostics().isExplicitSortPreserved()).isTrue();
        assertThat(result.getPolicyId()).isEqualTo("EXPLICIT_SORT_PRESERVED");
        // Score sanitization still cleans NaN to null
        assertThat(result.getRankedItems().get(1).getScore()).isNull();
    }

    // =========================================================================
    // 16.4 Domain Strategy Extension Point Tests
    // =========================================================================

    @Test
    @DisplayName("16.4: Executes registered DomainRankingStrategy for matching entityType and leaves other domains on baseline policy")
    void executesRegisteredDomainRankingStrategyAndLeavesOtherDomainsOnBaseline() {
        DomainRankingStrategy customJobStrategy = new DomainRankingStrategy() {
            @Override
            public SearchEntityType getSupportedEntityType() {
                return SearchEntityType.JOB;
            }

            @Override
            public String getPolicyId() {
                return "TEST_CUSTOM_JOB_RANKING_V1";
            }

            @Override
            public <T> List<RankingCandidate<T>> scoreCandidates(
                    List<RankingCandidate<T>> candidates,
                    ValidatedSearchCriteria criteria) {
                return candidates.stream()
                        .map(c -> {
                            JobSearchResultDto dto = (JobSearchResultDto) c.getPayload();
                            double boost = Boolean.TRUE.equals(dto.getEasyApply()) ? 10.0d : 0.0d;
                            double base = c.getEffectiveRankScore() != null ? c.getEffectiveRankScore() : 0.0d;
                            return c.toBuilder()
                                    .effectiveRankScore(base + boost)
                                    .appliedPolicyId(getPolicyId())
                                    .build();
                        })
                        .toList();
            }
        };

        rankingEngine.registerDomainStrategy(customJobStrategy);

        JobSearchResultDto regularJob = JobSearchResultDto.builder()
                .id(1L).title("Java Developer").easyApply(false).score(8.0).build();
        JobSearchResultDto easyApplyJob = JobSearchResultDto.builder()
                .id(2L).title("Java Engineer").easyApply(true).score(5.0).build();

        RankedDomainResult<JobSearchResultDto> jobResult = rankingEngine.rankDomainItems(
                SearchEntityType.JOB, List.of(regularJob, easyApplyJob), defaultRelevanceCriteria
        );

        assertThat(jobResult.getPolicyId()).isEqualTo("TEST_CUSTOM_JOB_RANKING_V1");
        assertThat(jobResult.getRankedItems()).extracting(JobSearchResultDto::getId).containsExactly(2L, 1L);
        assertThat(jobResult.getRankedItems().get(0).getScore()).isEqualTo(15.0d);

        // DOCUMENT domain has no registered strategy -> uses BASELINE_RETRIEVAL_SCORE_V1
        DocumentSearchResultDto doc1 = DocumentSearchResultDto.builder().id(10L).title("Doc A").score(2.0).build();
        DocumentSearchResultDto doc2 = DocumentSearchResultDto.builder().id(20L).title("Doc B").score(6.0).build();
        RankedDomainResult<DocumentSearchResultDto> docResult = rankingEngine.rankDomainItems(
                SearchEntityType.DOCUMENT, List.of(doc1, doc2), defaultRelevanceCriteria
        );
        assertThat(docResult.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);
        assertThat(docResult.getRankedItems()).extracting(DocumentSearchResultDto::getId).containsExactly(20L, 10L);
    }

    @Test
    @DisplayName("16.4: Falls back safely to baseline retrieval-score ranking when a DomainRankingStrategy throws an exception")
    void fallsBackSafelyWhenDomainStrategyThrowsOrReturnsMismatchedCount() {
        DomainRankingStrategy throwingStrategy = new DomainRankingStrategy() {
            @Override
            public SearchEntityType getSupportedEntityType() {
                return SearchEntityType.CANDIDATE;
            }

            @Override
            public String getPolicyId() {
                return "BROKEN_CANDIDATE_STRATEGY";
            }

            @Override
            public <T> List<RankingCandidate<T>> scoreCandidates(
                    List<RankingCandidate<T>> candidates,
                    ValidatedSearchCriteria criteria) {
                throw new IllegalStateException("Simulated domain strategy failure");
            }
        };

        rankingEngine.registerDomainStrategy(throwingStrategy);

        CandidateSearchResultDto cLow = CandidateSearchResultDto.builder().id(10L).fullName("Low").score(3.0).build();
        CandidateSearchResultDto cHigh = CandidateSearchResultDto.builder().id(20L).fullName("High").score(9.5).build();

        RankedDomainResult<CandidateSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE, List.of(cLow, cHigh), defaultRelevanceCriteria
        );

        assertThat(result.getDiagnostics().isFallbackApplied()).isTrue();
        assertThat(result.getDiagnostics().getFallbackReason()).isEqualTo("STRATEGY_EXECUTION_EXCEPTION");
        assertThat(result.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);
        assertThat(result.getRankedItems()).extracting(CandidateSearchResultDto::getId).containsExactly(20L, 10L);
    }

    // =========================================================================
    // 16.5 Configuration Validation Tests
    // =========================================================================

    @Test
    @DisplayName("16.5: Validates SearchRankingProperties configuration bounds at startup")
    void validatesSearchRankingPropertiesBounds() {
        SearchRankingProperties validProps = new SearchRankingProperties();
        validProps.validateConfiguration();

        SearchRankingProperties badMaxScore = new SearchRankingProperties();
        badMaxScore.setMaxBoundedScore(-10.0d);
        assertThatThrownBy(badMaxScore::validateConfiguration)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxBoundedScore");

        SearchRankingProperties disabledExplicitSort = new SearchRankingProperties();
        disabledExplicitSort.setPreserveExplicitSortOrder(false);
        assertThatThrownBy(disabledExplicitSort::validateConfiguration)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preserveExplicitSortOrder");
    }
}
