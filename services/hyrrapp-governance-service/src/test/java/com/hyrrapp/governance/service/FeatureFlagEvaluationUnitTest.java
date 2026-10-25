package com.hyrrapp.governance.service;

import com.hyrrapp.governance.dto.FeatureEvaluationRequest;
import com.hyrrapp.governance.dto.FeatureEvaluationResponse;
import com.hyrrapp.governance.model.GovernanceFeatureFlag;
import com.hyrrapp.governance.repository.GovernanceFeatureFlagRepository;
import com.hyrrapp.governance.service.impl.FeatureFlagServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests — Deterministic Feature Flag Evaluation")
class FeatureFlagEvaluationUnitTest {

    @Mock
    private GovernanceFeatureFlagRepository featureFlagRepository;

    @Mock
    private AuditLogService auditLogService;

    private FeatureFlagServiceImpl featureFlagService;

    @BeforeEach
    void setUp() {
        featureFlagService = new FeatureFlagServiceImpl(featureFlagRepository, auditLogService);
    }

    @Test
    @DisplayName("Evaluate non-existent flag returns disabled with FLAG_NOT_FOUND")
    void testNonExistentFlag() {
        when(featureFlagRepository.findByFlagKey("unknown.flag")).thenReturn(Optional.empty());

        FeatureEvaluationResponse response = featureFlagService.evaluateFeature(
                FeatureEvaluationRequest.builder().flagKey("unknown.flag").build()
        );

        assertThat(response.isEnabled()).isFalse();
        assertThat(response.getReason()).isEqualTo("FLAG_NOT_FOUND");
    }

    @Test
    @DisplayName("Evaluate archived flag returns disabled with FLAG_ARCHIVED")
    void testArchivedFlag() {
        GovernanceFeatureFlag flag = GovernanceFeatureFlag.builder()
                .flagKey("archived.flag")
                .status("ARCHIVED")
                .enabled(false)
                .build();
        when(featureFlagRepository.findByFlagKey("archived.flag")).thenReturn(Optional.of(flag));

        FeatureEvaluationResponse response = featureFlagService.evaluateFeature(
                FeatureEvaluationRequest.builder().flagKey("archived.flag").build()
        );

        assertThat(response.isEnabled()).isFalse();
        assertThat(response.getReason()).isEqualTo("FLAG_ARCHIVED");
    }

    @Test
    @DisplayName("Evaluate disabled flag returns disabled with FLAG_DISABLED")
    void testDisabledFlag() {
        GovernanceFeatureFlag flag = GovernanceFeatureFlag.builder()
                .flagKey("disabled.flag")
                .status("DISABLED")
                .enabled(false)
                .build();
        when(featureFlagRepository.findByFlagKey("disabled.flag")).thenReturn(Optional.of(flag));

        FeatureEvaluationResponse response = featureFlagService.evaluateFeature(
                FeatureEvaluationRequest.builder().flagKey("disabled.flag").build()
        );

        assertThat(response.isEnabled()).isFalse();
        assertThat(response.getReason()).isEqualTo("FLAG_DISABLED");
    }

    @Test
    @DisplayName("Evaluate globally enabled flag returns true with GLOBAL_ENABLED")
    void testGloballyEnabledFlag() {
        GovernanceFeatureFlag flag = GovernanceFeatureFlag.builder()
                .flagKey("global.feature")
                .status("ACTIVE")
                .enabled(true)
                .rolloutPercentage(100)
                .build();
        when(featureFlagRepository.findByFlagKey("global.feature")).thenReturn(Optional.of(flag));

        FeatureEvaluationResponse response = featureFlagService.evaluateFeature(
                FeatureEvaluationRequest.builder().flagKey("global.feature").userId("user-123").build()
        );

        assertThat(response.isEnabled()).isTrue();
        assertThat(response.getReason()).isEqualTo("GLOBAL_ENABLED");
    }

    @Test
    @DisplayName("Evaluate percentage rollout is deterministic for a given user")
    void testDeterministicRollout() {
        GovernanceFeatureFlag flag = GovernanceFeatureFlag.builder()
                .flagKey("pilot.feature")
                .status("PILOT")
                .enabled(true)
                .rolloutPercentage(50)
                .build();
        when(featureFlagRepository.findByFlagKey("pilot.feature")).thenReturn(Optional.of(flag));

        FeatureEvaluationRequest request = FeatureEvaluationRequest.builder()
                .flagKey("pilot.feature")
                .userId("consistent-user-456")
                .build();

        FeatureEvaluationResponse firstEvaluation = featureFlagService.evaluateFeature(request);

        // Repeat 10 times to verify no flapping/random variance
        for (int i = 0; i < 10; i++) {
            FeatureEvaluationResponse subsequent = featureFlagService.evaluateFeature(request);
            assertThat(subsequent.isEnabled()).isEqualTo(firstEvaluation.isEnabled());
            assertThat(subsequent.getReason()).isEqualTo(firstEvaluation.getReason());
        }
    }
}
