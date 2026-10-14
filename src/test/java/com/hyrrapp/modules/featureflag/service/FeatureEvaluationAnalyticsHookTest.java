package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.featureflag.dto.EvaluationReasonCode;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationContext;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationResult;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.impl.FeatureEvaluationEngineImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FeatureEvaluationAnalyticsHookTest {

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private EnvironmentRepository environmentRepository;

    @Mock
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Mock
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Mock
    private FeatureFlagRolloutRepository rolloutRepository;

    @Mock
    private DeterministicRolloutBucketService rolloutBucketService;

    @Mock
    private RuntimeEnvironmentResolver runtimeEnvironmentResolver;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private FeatureFlagCompanyOverrideRepository companyOverrideRepository;

    @Mock
    private FeatureFlagDependencyRepository dependencyRepository;

    @Mock
    private FeatureEvaluationAnalyticsRecorder analyticsRecorder;

    @InjectMocks
    private FeatureEvaluationEngineImpl evaluationEngine;

    private Environment productionEnv;
    private FeatureFlag testFlag;
    private FeatureFlagEnvironmentConfig testConfig;

    @BeforeEach
    void setUp() {
        productionEnv = Environment.builder()
                .id(1L)
                .key("production")
                .name("Production")
                .status(EnvironmentStatus.ACTIVE)
                .build();

        testFlag = FeatureFlag.builder()
                .id(10L)
                .flagKey("ANALYTICS_TEST_FLAG")
                .name("Analytics Test Flag")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        testConfig = FeatureFlagEnvironmentConfig.builder()
                .id(100L)
                .featureFlag(testFlag)
                .environment(productionEnv)
                .enabled(true)
                .build();

        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(productionEnv));
        when(featureFlagRepository.findByFlagKey("ANALYTICS_TEST_FLAG")).thenReturn(Optional.of(testFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("ANALYTICS_TEST_FLAG", "production"))
                .thenReturn(Optional.of(testConfig));
        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(eq(10L), eq(DependencyStatus.ACTIVE)))
                .thenReturn(Collections.emptyList());
        when(ruleRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                eq("ANALYTICS_TEST_FLAG"), eq("production"), any()))
                .thenReturn(Collections.emptyList());
        when(rolloutRepository.findByFeatureFlagIdAndEnvironmentId(10L, 1L)).thenReturn(Collections.emptyList());
    }

    @Test
    @DisplayName("Evaluation records analytics hook at depth 0")
    void testEvaluationRecordsAnalyticsHookAtDepthZero() {
        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .environmentKey("production")
                .userId(1L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("ANALYTICS_TEST_FLAG", context);

        assertThat(result.isEnabled()).isTrue();
        verify(analyticsRecorder, times(1)).recordEvaluation(
                eq(result),
                eq(context),
                anyLong(),
                eq(0)
        );
    }

    @Test
    @DisplayName("Analytics recording failure does not fail or alter evaluation result")
    void testAnalyticsRecordingFailureDoesNotFailEvaluation() {
        doThrow(new RuntimeException("Analytics buffer failure"))
                .when(analyticsRecorder)
                .recordEvaluation(any(), any(), anyLong(), anyInt());

        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .environmentKey("production")
                .userId(1L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("ANALYTICS_TEST_FLAG", context);

        assertThat(result).isNotNull();
        assertThat(result.isEnabled()).isTrue();
    }
}
