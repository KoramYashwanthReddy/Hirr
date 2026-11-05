package com.hyrrapp.search.ranking.crossdomain;

import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import com.hyrrapp.search.ranking.SearchRankingProperties;
import com.hyrrapp.search.ranking.config.SearchRankingAuditService;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Feature flag and runtime configuration tests for Cross-Domain Processing (Module 30).
 */
@DisplayName("Module 30 — Cross Domain Feature Flag and Dynamic Configuration Tests")
class CrossDomainFeatureFlagTest {

    private SearchRankingProperties properties;
    private SearchRankingConfigurationServiceImpl configService;
    private CrossDomainDeduplicator deduplicator;
    private CrossDomainDiversifier diversifier;
    private CrossDomainResultProcessor processor;

    private SearchSortOption relevanceSort;

    @BeforeEach
    void setUp() {
        properties = new SearchRankingProperties();
        configService = new SearchRankingConfigurationServiceImpl(properties, new SearchRankingAuditService());
        configService.initialize();

        deduplicator = new CrossDomainDeduplicator();
        diversifier = new CrossDomainDiversifier(configService);
        processor = new CrossDomainResultProcessor(deduplicator, diversifier, configService);

        relevanceSort = SearchSortOption.builder()
                .canonicalKey("relevance")
                .openSearchFieldPath("_score")
                .direction("DESC")
                .build();
    }

    @Test
    @DisplayName("Should deduplicate items when cross-domain deduplication flag is enabled")
    void shouldDeduplicateWhenFlagEnabled() {
        UniversalSearchHitDto hit1 = createHit("job:100", "JOB", 100L, 0, 4.0d, "Acme");
        UniversalSearchHitDto hit2 = createHit("job:100", "JOB", 100L, 1, 3.0d, "Acme");

        CrossDomainResultProcessor.ProcessingResult result = processor.process(
                List.of(hit1, hit2), relevanceSort, 10, 2, null
        );

        assertThat(result.diagnostics().getInitialHitCount()).isEqualTo(2);
        assertThat(result.diagnostics().getDeduplicatedHitCount()).isEqualTo(1);
        assertThat(result.diagnostics().getDuplicatesRemovedCount()).isEqualTo(1);
        assertThat(result.blendedHits()).hasSize(1);
    }

    @Test
    @DisplayName("Should bypass deduplication when cross-domain deduplication flag is disabled")
    void shouldBypassDeduplicationWhenFlagDisabled() {
        configService.toggleFeatureFlag("cross-domain-deduplication-enabled", false, "admin@hyrrapp.com");

        UniversalSearchHitDto hit1 = createHit("job:100", "JOB", 100L, 0, 4.0d, "Acme");
        UniversalSearchHitDto hit2 = createHit("job:100", "JOB", 100L, 1, 3.0d, "Acme");

        CrossDomainResultProcessor.ProcessingResult result = processor.process(
                List.of(hit1, hit2), relevanceSort, 10, 2, null
        );

        assertThat(result.diagnostics().getInitialHitCount()).isEqualTo(2);
        assertThat(result.diagnostics().getDeduplicatedHitCount()).isEqualTo(2);
        assertThat(result.diagnostics().getDuplicatesRemovedCount()).isEqualTo(0);
        assertThat(result.blendedHits()).hasSize(2);
    }

    @Test
    @DisplayName("Should bypass diversification and record FEATURE_FLAG_DISABLED when diversification flag is disabled")
    void shouldBypassDiversificationWhenFlagDisabled() {
        configService.toggleFeatureFlag("cross-domain-diversification-enabled", false, "admin@hyrrapp.com");

        UniversalSearchHitDto h1 = createHit("job:1", "JOB", 1L, 0, 4.0d, "Company A");
        UniversalSearchHitDto h2 = createHit("job:2", "JOB", 2L, 1, 3.8d, "Company B");
        UniversalSearchHitDto h3 = createHit("job:3", "JOB", 3L, 2, 3.5d, "Company C");
        UniversalSearchHitDto h4 = createHit("company:1", "COMPANY", 1L, 0, 3.0d, "Company D");

        CrossDomainResultProcessor.ProcessingResult result = processor.process(
                List.of(h1, h2, h3, h4), relevanceSort, 10, 2, null
        );

        assertThat(result.diagnostics().isDiversificationApplied()).isFalse();
        assertThat(result.diagnostics().getDiversificationSkippedReason()).isEqualTo("FEATURE_FLAG_DISABLED");
    }

    private UniversalSearchHitDto createHit(String canonicalId, String domain, Long entityId, int rank, Double score, String company) {
        return UniversalSearchHitDto.builder()
                .canonicalId(canonicalId)
                .entityType(domain)
                .entityId(entityId)
                .title("Title " + canonicalId)
                .subtitle(company)
                .domainRank(rank)
                .rawScore(score)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
