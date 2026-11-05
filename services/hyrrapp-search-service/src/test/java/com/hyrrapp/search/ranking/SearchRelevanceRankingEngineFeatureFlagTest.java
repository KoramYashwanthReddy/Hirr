package com.hyrrapp.search.ranking;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.ranking.candidate.CandidateRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.config.SearchRankingAuditService;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationServiceImpl;
import com.hyrrapp.search.ranking.job.JobRelevanceRankingStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Feature flag integration tests for SearchRelevanceRankingEngine (Module 30).
 */
@DisplayName("Module 30 — Search Relevance Ranking Engine Feature Flag Tests")
class SearchRelevanceRankingEngineFeatureFlagTest {

    private SearchRankingProperties properties;
    private SearchRankingConfigurationServiceImpl configService;
    private SearchRelevanceRankingEngine engine;
    private ValidatedSearchCriteria criteria;

    @BeforeEach
    void setUp() {
        properties = new SearchRankingProperties();
        configService = new SearchRankingConfigurationServiceImpl(properties, new SearchRankingAuditService());
        configService.initialize();

        CandidateRelevanceRankingStrategy candidateStrategy = new CandidateRelevanceRankingStrategy();
        JobRelevanceRankingStrategy jobStrategy = new JobRelevanceRankingStrategy();

        engine = new SearchRelevanceRankingEngine(
                properties,
                List.of(candidateStrategy, jobStrategy),
                configService
        );

        criteria = ValidatedSearchCriteria.builder()
                .correlationId("corr-flag-test")
                .sanitizedQuery("java spring")
                .sort("relevance")
                .sortOption(SearchSortOption.builder()
                        .canonicalKey("relevance")
                        .openSearchFieldPath("_score")
                        .direction("DESC")
                        .build())
                .page(0)
                .size(10)
                .build();
    }

    @Test
    @DisplayName("Should execute candidate ranking strategy when feature flag is enabled")
    void shouldExecuteCandidateStrategyWhenEnabled() {
        CandidateSearchResultDto c1 = CandidateSearchResultDto.builder()
                .id(101L)
                .headline("Senior Java Engineer")
                .skills(List.of("Java", "Spring"))
                .score(1.0d)
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = engine.rankDomainItems(
                SearchEntityType.CANDIDATE, List.of(c1), criteria
        );

        assertThat(result.getPolicyId()).isEqualTo(CandidateRelevanceRankingStrategy.POLICY_ID);
        assertThat(result.getDiagnostics().isFallbackApplied()).isFalse();
    }

    @Test
    @DisplayName("Should bypass candidate ranking strategy and preserve baseline scores when flag is disabled")
    void shouldBypassCandidateStrategyWhenFlagDisabled() {
        configService.toggleFeatureFlag("candidate-ranking-enabled", false, "admin@hyrrapp.com");

        CandidateSearchResultDto c1 = CandidateSearchResultDto.builder()
                .id(101L)
                .headline("Senior Java Engineer")
                .skills(List.of("Java", "Spring"))
                .score(1.0d)
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = engine.rankDomainItems(
                SearchEntityType.CANDIDATE, List.of(c1), criteria
        );

        assertThat(result.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);
        assertThat(result.getDiagnostics().isFallbackApplied()).isTrue();
        assertThat(result.getDiagnostics().getFallbackReason()).isEqualTo("FEATURE_FLAG_DISABLED");
        assertThat(result.getRankedItems().get(0).getScore()).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Should bypass job ranking strategy and record FEATURE_FLAG_DISABLED when job flag is disabled")
    void shouldBypassJobStrategyWhenFlagDisabled() {
        configService.toggleFeatureFlag("job-ranking-enabled", false, "admin@hyrrapp.com");

        JobSearchResultDto j1 = JobSearchResultDto.builder()
                .id(201L)
                .title("Java Developer")
                .skills(List.of("Java"))
                .status("ACTIVE")
                .score(2.5d)
                .build();

        RankedDomainResult<JobSearchResultDto> result = engine.rankDomainItems(
                SearchEntityType.JOB, List.of(j1), criteria
        );

        assertThat(result.getPolicyId()).isEqualTo(SearchRankingProperties.DEFAULT_BASELINE_POLICY_ID);
        assertThat(result.getDiagnostics().isFallbackApplied()).isTrue();
        assertThat(result.getDiagnostics().getFallbackReason()).isEqualTo("FEATURE_FLAG_DISABLED");
    }

    @Test
    @DisplayName("Should preserve retrieval order without sorting when overall ranking is disabled")
    void shouldPreserveRetrievalOrderWhenRankingDisabled() {
        properties.setEnabled(false);
        configService.initialize();

        JobSearchResultDto j1 = JobSearchResultDto.builder().id(201L).title("Low Score").status("ACTIVE").score(1.0d).build();
        JobSearchResultDto j2 = JobSearchResultDto.builder().id(202L).title("High Score").status("ACTIVE").score(9.0d).build();

        RankedDomainResult<JobSearchResultDto> result = engine.rankDomainItems(
                SearchEntityType.JOB, List.of(j1, j2), criteria
        );

        assertThat(result.getDiagnostics().isFallbackApplied()).isTrue();
        assertThat(result.getDiagnostics().getFallbackReason()).isEqualTo("RANKING_DISABLED");
        // Retrieval order preserved (j1 before j2) rather than score sorted (j2 before j1)
        assertThat(result.getRankedItems().get(0).getId()).isEqualTo(201L);
        assertThat(result.getRankedItems().get(1).getId()).isEqualTo(202L);
    }
}

