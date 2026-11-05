package com.hyrrapp.search.ranking.config;

import com.hyrrapp.search.ranking.SearchRankingProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for SearchRankingConfigurationServiceImpl (Module 30).
 */
@DisplayName("Module 30 — Search Ranking Configuration Service Unit Tests")
class SearchRankingConfigurationServiceTest {

    private SearchRankingProperties properties;
    private SearchRankingAuditService auditService;
    private SearchRankingConfigurationServiceImpl configurationService;

    @BeforeEach
    void setUp() {
        properties = new SearchRankingProperties();
        auditService = new SearchRankingAuditService();
        configurationService = new SearchRankingConfigurationServiceImpl(properties, auditService);
        configurationService.initialize();
    }

    @Test
    @DisplayName("Should initialize snapshot with version 1 and default feature flag states")
    void shouldInitializeWithVersionOne() {
        RankingConfigurationSnapshotDto snapshot = configurationService.getSnapshot();

        assertThat(snapshot.getVersion()).isEqualTo(1L);
        assertThat(snapshot.isEnabled()).isTrue();
        assertThat(snapshot.getDefaultPolicyId()).isEqualTo("BASELINE_RETRIEVAL_SCORE_V1");
        assertThat(snapshot.getMaxBoundedScore()).isEqualTo(10_000.0d);
        assertThat(snapshot.isPreserveExplicitSortOrder()).isTrue();

        assertThat(configurationService.isRankingEnabled()).isTrue();
        assertThat(configurationService.isCandidateRankingEnabled()).isTrue();
        assertThat(configurationService.isJobRankingEnabled()).isTrue();
        assertThat(configurationService.isCompanyRankingEnabled()).isTrue();
        assertThat(configurationService.isDocumentRankingEnabled()).isTrue();
        assertThat(configurationService.isCrossDomainDiversificationEnabled()).isTrue();
        assertThat(configurationService.isCrossDomainDeduplicationEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should update configuration atomically and increment version")
    void shouldUpdateConfigurationAtomically() {
        RankingConfigurationUpdateCommand command = RankingConfigurationUpdateCommand.builder()
                .maxBoundedScore(5000.0d)
                .crossDomain(CrossDomainConfigDto.builder()
                        .maxConsecutivePerDomain(3)
                        .maxConsecutivePerOrganization(2)
                        .maxLookaheadWindow(8)
                        .build())
                .candidateWeights(CandidateWeightsConfigDto.builder()
                        .primarySkillMatchWeight(2.0d)
                        .build())
                .build();

        RankingConfigurationSnapshotDto updated = configurationService.updateConfiguration(command, "admin@hyrrapp.com");

        assertThat(updated.getVersion()).isEqualTo(2L);
        assertThat(updated.getMaxBoundedScore()).isEqualTo(5000.0d);
        assertThat(updated.getLastUpdatedBy()).isEqualTo("admin@hyrrapp.com");
        assertThat(updated.getCrossDomain().getMaxConsecutivePerDomain()).isEqualTo(3);
        assertThat(updated.getCandidateWeights().getPrimarySkillMatchWeight()).isEqualTo(2.0d);

        // Verify audit log
        List<SearchRankingAuditRecord> auditLog = configurationService.getAuditLog();
        assertThat(auditLog).isNotEmpty();
        SearchRankingAuditRecord latest = auditLog.get(0);
        assertThat(latest.getAction()).isEqualTo("UPDATE_CONFIG");
        assertThat(latest.getActor()).isEqualTo("admin@hyrrapp.com");
        assertThat(latest.getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    @DisplayName("Should reject disabling preserveExplicitSortOrder and leave snapshot untouched")
    void shouldRejectDisablingExplicitSortOrderPreservation() {
        RankingConfigurationUpdateCommand command = RankingConfigurationUpdateCommand.builder()
                .preserveExplicitSortOrder(false)
                .build();

        assertThatThrownBy(() -> configurationService.updateConfiguration(command, "bad-actor@hyrrapp.com"))
                .isInstanceOf(RankingConfigurationValidationException.class)
                .hasMessageContaining("Explicit sort order preservation is a mandatory search invariant");

        RankingConfigurationSnapshotDto snapshot = configurationService.getSnapshot();
        assertThat(snapshot.getVersion()).isEqualTo(1L);
        assertThat(snapshot.isPreserveExplicitSortOrder()).isTrue();

        // Verify rejection recorded in audit log
        List<SearchRankingAuditRecord> auditLog = configurationService.getAuditLog();
        assertThat(auditLog).isNotEmpty();
        SearchRankingAuditRecord latest = auditLog.get(0);
        assertThat(latest.getStatus()).isEqualTo("REJECTED");
        assertThat(latest.getActor()).isEqualTo("bad-actor@hyrrapp.com");
    }

    @Test
    @DisplayName("Should reject out-of-bounds parameters and leave snapshot untouched")
    void shouldRejectOutOfBoundsParameters() {
        RankingConfigurationUpdateCommand command = RankingConfigurationUpdateCommand.builder()
                .maxBoundedScore(-10.0d)
                .build();

        assertThatThrownBy(() -> configurationService.updateConfiguration(command, "admin@hyrrapp.com"))
                .isInstanceOf(RankingConfigurationValidationException.class);

        assertThat(configurationService.getSnapshot().getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should toggle individual feature flag atomically and update query evaluation")
    void shouldToggleFeatureFlagAtomically() {
        RankingConfigurationSnapshotDto updated = configurationService.toggleFeatureFlag(
                "candidate-ranking-enabled", false, "ops@hyrrapp.com"
        );

        assertThat(updated.getVersion()).isEqualTo(2L);
        assertThat(configurationService.isCandidateRankingEnabled()).isFalse();
        assertThat(configurationService.isJobRankingEnabled()).isTrue();

        Map<String, Boolean> flags = configurationService.getFeatureFlags();
        assertThat(flags.get("candidate-ranking-enabled")).isFalse();
        assertThat(flags.get("job-ranking-enabled")).isTrue();

        List<SearchRankingAuditRecord> auditLog = configurationService.getAuditLog();
        SearchRankingAuditRecord record = auditLog.get(0);
        assertThat(record.getAction()).isEqualTo("TOGGLE_FEATURE_FLAG");
        assertThat(record.getTargetProperty()).isEqualTo("candidate-ranking-enabled");
        assertThat(record.getPreviousValue()).isEqualTo("true");
        assertThat(record.getNewValue()).isEqualTo("false");
    }

    @Test
    @DisplayName("Should reject unknown feature flag key on toggle")
    void shouldRejectUnknownFeatureFlagKey() {
        assertThatThrownBy(() -> configurationService.toggleFeatureFlag("unknown_flag", true, "admin@hyrrapp.com"))
                .isInstanceOf(RankingConfigurationValidationException.class)
                .hasMessageContaining("Unknown ranking feature flag key");

        assertThat(configurationService.getSnapshot().getVersion()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should reset configuration and feature flags to Spring environment defaults")
    void shouldResetToDefaults() {
        configurationService.toggleFeatureFlag("job-ranking-enabled", false, "admin@hyrrapp.com");
        assertThat(configurationService.isJobRankingEnabled()).isFalse();

        RankingConfigurationSnapshotDto reset = configurationService.resetToDefaults("superadmin@hyrrapp.com");
        assertThat(reset.getVersion()).isEqualTo(3L);
        assertThat(configurationService.isJobRankingEnabled()).isTrue();
        assertThat(reset.getLastUpdatedBy()).isEqualTo("superadmin@hyrrapp.com");
    }
}

