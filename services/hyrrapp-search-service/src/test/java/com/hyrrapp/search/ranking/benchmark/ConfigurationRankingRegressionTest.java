package com.hyrrapp.search.ranking.benchmark;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import com.hyrrapp.search.ranking.RankedDomainResult;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.SearchRelevanceRankingEngine;
import com.hyrrapp.search.ranking.candidate.CandidateRelevanceRankingStrategy;
import com.hyrrapp.search.ranking.config.SearchRankingAuditService;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationService;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationServiceImpl;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainDeduplicator;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainDiversifier;
import com.hyrrapp.search.ranking.crossdomain.CrossDomainResultProcessor;
import com.hyrrapp.search.ranking.job.JobRelevanceRankingStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression and behavioral tests for Module 31 verifying that Module 30 Configuration
 * and Feature Flags interact deterministically with ranking strategies and cross-domain blending.
 */
@DisplayName("Module 31 — Configuration and Feature Flag Ranking Regression Tests")
class ConfigurationRankingRegressionTest {

    private SearchRankingProperties properties;
    private SearchRankingConfigurationService configurationService;
    private SearchRelevanceRankingEngine rankingEngine;
    private CrossDomainResultProcessor crossDomainProcessor;
    private SearchSortOption relevanceSort;

    @BeforeEach
    void setUp() {
        properties = new SearchRankingProperties();
        SearchRankingAuditService auditService = new SearchRankingAuditService();
        SearchRankingConfigurationServiceImpl configImpl = new SearchRankingConfigurationServiceImpl(properties, auditService);
        configImpl.initialize();
        configurationService = configImpl;

        CandidateRelevanceRankingStrategy candidateStrategy = new CandidateRelevanceRankingStrategy();
        JobRelevanceRankingStrategy jobStrategy = new JobRelevanceRankingStrategy();

        rankingEngine = new SearchRelevanceRankingEngine(
                properties,
                List.of(candidateStrategy, jobStrategy),
                configurationService
        );

        crossDomainProcessor = new CrossDomainResultProcessor(
                new CrossDomainDeduplicator(),
                new CrossDomainDiversifier(),
                configurationService
        );

        relevanceSort = SearchSortOption.builder()
                .canonicalKey("relevance")
                .openSearchFieldPath("_score")
                .direction("DESC")
                .build();
    }

    @Test
    @DisplayName("Candidate ranking disabled flag causes ranking engine to fallback with FEATURE_FLAG_DISABLED")
    void shouldFallbackWhenCandidateRankingDisabled() {
        configurationService.toggleFeatureFlag("candidate-ranking-enabled", false, "admin@hyrrapp.com");

        CandidateSearchResultDto candidate = CandidateSearchResultDto.builder()
                .id(101L)
                .headline("Java Architect")
                .score(1.0d)
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .sanitizedQuery("Java Architect")
                .sort("relevance")
                .sortOption(relevanceSort)
                .build();

        RankedDomainResult<CandidateSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.CANDIDATE,
                Collections.singletonList(candidate),
                criteria
        );

        assertThat(result.getDiagnostics().isFallbackApplied()).isTrue();
        assertThat(result.getDiagnostics().getFallbackReason()).isEqualTo("FEATURE_FLAG_DISABLED");
        assertThat(result.getRankedItems()).hasSize(1);
        assertThat(result.getRankedItems().get(0).getScore()).isEqualTo(1.0d);
    }

    @Test
    @DisplayName("Job ranking disabled flag causes ranking engine to fallback with FEATURE_FLAG_DISABLED")
    void shouldFallbackWhenJobRankingDisabled() {
        configurationService.toggleFeatureFlag("job-ranking-enabled", false, "admin@hyrrapp.com");

        JobSearchResultDto job = JobSearchResultDto.builder()
                .id(201L)
                .title("Staff Java Engineer")
                .score(1.5d)
                .build();

        ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                .sanitizedQuery("Java Engineer")
                .sort("relevance")
                .sortOption(relevanceSort)
                .build();

        RankedDomainResult<JobSearchResultDto> result = rankingEngine.rankDomainItems(
                SearchEntityType.JOB,
                Collections.singletonList(job),
                criteria
        );

        assertThat(result.getDiagnostics().isFallbackApplied()).isTrue();
        assertThat(result.getDiagnostics().getFallbackReason()).isEqualTo("FEATURE_FLAG_DISABLED");
        assertThat(result.getRankedItems()).hasSize(1);
        assertThat(result.getRankedItems().get(0).getScore()).isEqualTo(1.5d);
    }

    @Test
    @DisplayName("Cross-domain diversification disabled flag skips burst dampening with reason FEATURE_FLAG_DISABLED")
    void shouldSkipDiversificationWhenFlagDisabled() {
        configurationService.toggleFeatureFlag("cross-domain-diversification-enabled", false, "admin@hyrrapp.com");

        // 3 consecutive candidates
        UniversalSearchHitDto hit1 = createHit("candidate:1", "candidate", 1L, 0, 10.0d, "Alice");
        UniversalSearchHitDto hit2 = createHit("candidate:2", "candidate", 2L, 1, 9.5d, "Bob");
        UniversalSearchHitDto hit3 = createHit("candidate:3", "candidate", 3L, 2, 9.0d, "Charlie");

        CrossDomainResultProcessor.ProcessingResult result = crossDomainProcessor.process(
                List.of(hit1, hit2, hit3),
                relevanceSort,
                10,
                1,
                null
        );

        assertThat(result.blendedHits()).hasSize(3);
        assertThat(result.diagnostics().isDiversificationApplied()).isFalse();
        assertThat(result.diagnostics().getDiversificationSkippedReason()).isEqualTo("FEATURE_FLAG_DISABLED");
    }

    @Test
    @DisplayName("Cross-domain deduplication disabled flag preserves duplicate cross-domain items")
    void shouldRetainDuplicatesWhenDeduplicationFlagDisabled() {
        configurationService.toggleFeatureFlag("cross-domain-deduplication-enabled", false, "admin@hyrrapp.com");

        UniversalSearchHitDto hit1 = createHit("job:101", "job", 101L, 0, 10.0d, "Software Engineer");
        UniversalSearchHitDto duplicateHit = createHit("job:101", "job", 101L, 1, 8.0d, "Software Engineer");

        CrossDomainResultProcessor.ProcessingResult result = crossDomainProcessor.process(
                List.of(hit1, duplicateHit),
                relevanceSort,
                10,
                1,
                null
        );

        // Deduplication disabled -> both hits retained
        assertThat(result.blendedHits()).hasSize(2);
        assertThat(result.diagnostics().getDuplicatesRemovedCount()).isEqualTo(0);
    }

    private UniversalSearchHitDto createHit(String canonicalId, String domain, Long entityId, int rank, Double score, String title) {
        return UniversalSearchHitDto.builder()
                .canonicalId(canonicalId)
                .entityType(domain)
                .entityId(entityId)
                .title(title)
                .domainRank(rank)
                .rawScore(score)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
