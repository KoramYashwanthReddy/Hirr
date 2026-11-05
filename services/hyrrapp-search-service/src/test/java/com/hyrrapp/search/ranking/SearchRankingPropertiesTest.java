package com.hyrrapp.search.ranking;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for SearchRankingProperties (Module 30).
 */
@DisplayName("Module 30 — Search Ranking Properties and Invariant Validation Tests")
class SearchRankingPropertiesTest {

    @Test
    @DisplayName("Should initialize with safe production defaults and pass validation")
    void shouldInitializeWithSafeDefaults() {
        SearchRankingProperties props = new SearchRankingProperties();
        props.validateConfiguration();

        assertThat(props.isEnabled()).isTrue();
        assertThat(props.getDefaultPolicyId()).isEqualTo("BASELINE_RETRIEVAL_SCORE_V1");
        assertThat(props.getMaxBoundedScore()).isEqualTo(10_000.0d);
        assertThat(props.isPreserveExplicitSortOrder()).isTrue();
        assertThat(props.isFallbackToRetrievalOrderOnStrategyFailure()).isTrue();

        assertThat(props.getFeatureFlags().isCandidateRankingEnabled()).isTrue();
        assertThat(props.getFeatureFlags().isJobRankingEnabled()).isTrue();
        assertThat(props.getFeatureFlags().isCompanyRankingEnabled()).isTrue();
        assertThat(props.getFeatureFlags().isDocumentRankingEnabled()).isTrue();
        assertThat(props.getFeatureFlags().isCrossDomainDiversificationEnabled()).isTrue();
        assertThat(props.getFeatureFlags().isCrossDomainDeduplicationEnabled()).isTrue();

        assertThat(props.getCrossDomain().getMaxConsecutivePerDomain()).isEqualTo(2);
        assertThat(props.getCrossDomain().getMaxConsecutivePerOrganization()).isEqualTo(1);
        assertThat(props.getCrossDomain().getMaxLookaheadWindow()).isEqualTo(6);
    }

    @Test
    @DisplayName("Should reject blank or null default policy ID")
    void shouldRejectBlankPolicyId() {
        SearchRankingProperties props = new SearchRankingProperties();
        props.setDefaultPolicyId("   ");

        assertThatThrownBy(props::validateConfiguration)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("defaultPolicyId must not be null or blank");
    }

    @Test
    @DisplayName("Should reject non-finite or out-of-bounds maxBoundedScore")
    void shouldRejectInvalidMaxBoundedScore() {
        SearchRankingProperties props = new SearchRankingProperties();

        props.setMaxBoundedScore(Double.NaN);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);

        props.setMaxBoundedScore(0.5d);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);

        props.setMaxBoundedScore(2_000_000.0d);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Should reject setting preserveExplicitSortOrder to false")
    void shouldRejectDisablingExplicitSortPreservation() {
        SearchRankingProperties props = new SearchRankingProperties();
        props.setPreserveExplicitSortOrder(false);

        assertThatThrownBy(props::validateConfiguration)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("preserveExplicitSortOrder must be true");
    }

    @Test
    @DisplayName("Should reject invalid cross-domain limits")
    void shouldRejectInvalidCrossDomainLimits() {
        SearchRankingProperties props = new SearchRankingProperties();

        props.getCrossDomain().setMaxConsecutivePerDomain(0);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);

        props.getCrossDomain().setMaxConsecutivePerDomain(2);
        props.getCrossDomain().setMaxConsecutivePerOrganization(6);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);

        props.getCrossDomain().setMaxConsecutivePerOrganization(1);
        props.getCrossDomain().setMaxLookaheadWindow(1);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Should reject invalid strategy weights")
    void shouldRejectInvalidStrategyWeights() {
        SearchRankingProperties props = new SearchRankingProperties();

        props.getCandidate().setPrimarySkillMatchWeight(-0.1d);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);

        props.getCandidate().setPrimarySkillMatchWeight(1.5d);
        props.getJob().setTitlePhraseMatchWeight(6.0d);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);

        props.getJob().setTitlePhraseMatchWeight(2.5d);
        props.getCompany().setMaxNameMatchBoost(Double.POSITIVE_INFINITY);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);

        props.getCompany().setMaxNameMatchBoost(2.5d);
        props.getDocument().setFilenameMatchWeight(4.0d);
        assertThatThrownBy(props::validateConfiguration).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Should correctly serialize feature flags map and lookup keys flexibly")
    void shouldSerializeAndLookupFeatureFlags() {
        SearchRankingProperties.RankingFeatureFlags flags = new SearchRankingProperties.RankingFeatureFlags();
        Map<String, Boolean> map = flags.toMap();

        assertThat(map).containsEntry("candidate-ranking-enabled", true)
                .containsEntry("job-ranking-enabled", true)
                .containsEntry("company-ranking-enabled", true)
                .containsEntry("document-ranking-enabled", true)
                .containsEntry("cross-domain-diversification-enabled", true)
                .containsEntry("cross-domain-deduplication-enabled", true);

        flags.setFlag("candidate-ranking-enabled", false);
        assertThat(flags.isCandidateRankingEnabled()).isFalse();

        flags.setFlag("jobRankingEnabled", false);
        assertThat(flags.isJobRankingEnabled()).isFalse();

        assertThat(flags.getFlag("candidate-ranking-enabled")).isFalse();
        assertThat(flags.getFlag("job_ranking_enabled")).isFalse();

        assertThatThrownBy(() -> flags.setFlag("non-existent-flag", true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown ranking feature flag");
    }
}

