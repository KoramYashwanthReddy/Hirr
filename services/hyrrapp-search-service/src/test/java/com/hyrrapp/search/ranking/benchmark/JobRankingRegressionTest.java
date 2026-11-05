package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.ranking.RankedDomainResult;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.SearchRelevanceRankingEngine;
import com.hyrrapp.search.ranking.job.JobRelevanceRankingStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test suite for Module 27 — Job and Recruitment Relevance Ranking (Module 31).
 */
@DisplayName("Module 31 — Job Ranking Regression Tests")
class JobRankingRegressionTest {

    private SearchRelevanceRankingEngine rankingEngine;
    private SearchRelevanceBenchmarkEngine benchmarkEngine;
    private EvaluationDataset dataset;

    @BeforeEach
    void setUp() {
        SearchRankingProperties properties = new SearchRankingProperties();
        JobRelevanceRankingStrategy jobStrategy = new JobRelevanceRankingStrategy();

        rankingEngine = new SearchRelevanceRankingEngine(
                properties,
                List.of(jobStrategy),
                null
        );

        benchmarkEngine = new SearchRelevanceBenchmarkEngine(rankingEngine, null, null, null);
        dataset = StandardRelevanceBenchmarkDatasets.canonicalDataset();
    }

    @Test
    @DisplayName("Should maintain high relevance ranking (NDCG@3 >= 0.85) for backend engineering job queries")
    void shouldEvaluateJobQueryStaffBackend() {
        BenchmarkQuery query = dataset.findQuery("JOB_01_STAFF_BACKEND").orElseThrow();
        List<JobSearchResultDto> fixtures = benchmarkEngine.createSyntheticJobFixtures();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("reg-job-01")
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

        RankedDomainResult<JobSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.JOB, fixtures, criteria
        );

        List<String> actualRankedIds = result.getRankedItems().stream()
                .map(j -> "job:" + j.getId())
                .toList();

        // Active Staff Backend Engineer (job:201) must rank #1
        assertThat(actualRankedIds.get(0)).isEqualTo("job:201");

        double ndcg3 = RankingMetrics.ndcgAtK(actualRankedIds, query.getJudgments(), 3);
        double mrr = RankingMetrics.reciprocalRank(actualRankedIds, query.getJudgments(), RelevanceGrade.PARTIALLY_RELEVANT);

        assertThat(ndcg3).isGreaterThanOrEqualTo(0.85d);
        assertThat(mrr).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Should maintain high relevance ranking for Data Platform Lead job queries")
    void shouldEvaluateJobQueryDataPlatform() {
        BenchmarkQuery query = dataset.findQuery("JOB_02_DATA_PLATFORM").orElseThrow();
        List<JobSearchResultDto> fixtures = benchmarkEngine.createSyntheticJobFixtures();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("reg-job-02")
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

        RankedDomainResult<JobSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.JOB, fixtures, criteria
        );

        List<String> actualRankedIds = result.getRankedItems().stream()
                .map(j -> "job:" + j.getId())
                .toList();

        // Data Platform Lead (job:204) must rank #1
        assertThat(actualRankedIds.get(0)).isEqualTo("job:204");

        double ndcg3 = RankingMetrics.ndcgAtK(actualRankedIds, query.getJudgments(), 3);
        assertThat(ndcg3).isGreaterThanOrEqualTo(0.85d);
    }

    @Test
    @DisplayName("Should enforce lifecycle eligibility guard: inactive/closed jobs must not receive valid scores")
    void shouldEnforceLifecycleEligibilityGuard() {
        JobSearchResultDto activeJob = JobSearchResultDto.builder()
                .id(201L)
                .title("DevOps Engineer")
                .status("ACTIVE")
                .score(2.0d)
                .build();

        JobSearchResultDto closedJob = JobSearchResultDto.builder()
                .id(202L)
                .title("DevOps Engineer")
                .status("CLOSED") // Inactive
                .score(2.0d)
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .correlationId("lifecycle-check")
                .sanitizedQuery("devops engineer")
                .sort("relevance")
                .build();

        RankedDomainResult<JobSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.JOB, List.of(closedJob, activeJob), criteria
        );

        // Active job must outrank closed job; closed job score must be neutralized/null
        assertThat(result.getRankedItems().get(0).getId()).isEqualTo(201L);
        assertThat(result.getRankedItems().get(1).getId()).isEqualTo(202L);
        assertThat(result.getRankedItems().get(1).getScore()).isNull();
    }
}

