package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.ranking.RankedDomainResult;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.SearchRelevanceRankingEngine;
import com.hyrrapp.search.ranking.candidate.CandidateRelevanceRankingStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test suite for Module 26 — Candidate Relevance Ranking (Module 31).
 */
@DisplayName("Module 31 — Candidate Ranking Regression Tests")
class CandidateRankingRegressionTest {

    private SearchRelevanceRankingEngine rankingEngine;
    private SearchRelevanceBenchmarkEngine benchmarkEngine;
    private EvaluationDataset dataset;

    @BeforeEach
    void setUp() {
        SearchRankingProperties properties = new SearchRankingProperties();
        CandidateRelevanceRankingStrategy candidateStrategy = new CandidateRelevanceRankingStrategy();

        rankingEngine = new SearchRelevanceRankingEngine(
                properties,
                List.of(candidateStrategy),
                null
        );

        benchmarkEngine = new SearchRelevanceBenchmarkEngine(rankingEngine, null, null, null);
        dataset = StandardRelevanceBenchmarkDatasets.canonicalDataset();
    }

    @Test
    @DisplayName("Should maintain high relevance ranking (NDCG@3 >= 0.85) for Java/Spring candidate queries")
    void shouldEvaluateCandidateQueryJavaSpring() {
        BenchmarkQuery query = dataset.findQuery("CAND_01_JAVA_SPRING").orElseThrow();
        List<CandidateSearchResultDto> fixtures = benchmarkEngine.createSyntheticCandidateFixtures();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("reg-cand-01")
                .sanitizedQuery(query.getQueryText())
                .sort("relevance")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(10)
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE, fixtures, criteria
        );

        List<String> actualRankedIds = result.getRankedItems().stream()
                .map(c -> "candidate:" + c.getId())
                .toList();

        // Assert top result is candidate:101
        assertThat(actualRankedIds.get(0)).isEqualTo("candidate:101");

        double ndcg3 = RankingMetrics.ndcgAtK(actualRankedIds, query.getJudgments(), 3);
        double mrr = RankingMetrics.reciprocalRank(actualRankedIds, query.getJudgments(), RelevanceGrade.PARTIALLY_RELEVANT);

        assertThat(ndcg3).isGreaterThanOrEqualTo(0.85d);
        assertThat(mrr).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Should maintain high relevance ranking for Frontend React candidate queries")
    void shouldEvaluateCandidateQueryReactFrontend() {
        BenchmarkQuery query = dataset.findQuery("CAND_02_REACT_FRONTEND").orElseThrow();
        List<CandidateSearchResultDto> fixtures = benchmarkEngine.createSyntheticCandidateFixtures();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("reg-cand-02")
                .sanitizedQuery(query.getQueryText())
                .sort("relevance")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(10)
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE, fixtures, criteria
        );

        List<String> actualRankedIds = result.getRankedItems().stream()
                .map(c -> "candidate:" + c.getId())
                .toList();

        // Candidate 104 (Principal Frontend React Developer) should rank #1
        assertThat(actualRankedIds.get(0)).isEqualTo("candidate:104");

        double ndcg3 = RankingMetrics.ndcgAtK(actualRankedIds, query.getJudgments(), 3);
        assertThat(ndcg3).isGreaterThanOrEqualTo(0.80d);
    }

    @Test
    @DisplayName("Should never reward protected characteristics or demographic attributes as relevance signals")
    void shouldEnsureFairnessWithoutDemographicBoosts() {
        CandidateSearchResultDto candidateA = CandidateSearchResultDto.builder()
                .id(101L)
                .headline("Software Engineer")
                .skills(List.of("Java"))
                .score(2.0d)
                .build();

        CandidateSearchResultDto candidateB = CandidateSearchResultDto.builder()
                .id(102L)
                .headline("Software Engineer")
                .skills(List.of("Java"))
                .score(2.0d)
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("fairness-check")
                .sanitizedQuery("software engineer")
                .sort("relevance")
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE, List.of(candidateA, candidateB), criteria
        );

        // Equal query match attributes must receive identical scores
        assertThat(result.getRankedItems().get(0).getScore())
                .isEqualTo(result.getRankedItems().get(1).getScore());
    }

    @Test
    @DisplayName("Should handle missing optional candidate fields without crash or score corruption")
    void shouldHandleMissingOptionalFieldsSafely() {
        CandidateSearchResultDto candidateSparse = CandidateSearchResultDto.builder()
                .id(109L)
                .headline(null)
                .skills(null)
                .location(null)
                .score(1.5d)
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("sparse-test")
                .sanitizedQuery("developer")
                .sort("relevance")
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE, List.of(candidateSparse), criteria
        );

        assertThat(result.getRankedItems()).hasSize(1);
        assertThat(result.getRankedItems().get(0).getScore()).isEqualTo(1.5d);
        assertThat(result.getDiagnostics().isFallbackApplied()).isFalse();
    }
}
