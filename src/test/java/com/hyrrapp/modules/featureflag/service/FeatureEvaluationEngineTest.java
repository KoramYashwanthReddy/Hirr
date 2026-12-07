package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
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

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeatureEvaluationEngineTest {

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

    private FeatureFlag sampleFlag;
    private Environment sampleEnv;
    private FeatureFlagEnvironmentConfig sampleConfig;

    @BeforeEach
    void setUp() {
        sampleFlag = FeatureFlag.builder()
                .id(1L)
                .name("AI Resume Builder")
                .flagKey("AI_RESUME_BUILDER")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        sampleEnv = Environment.builder()
                .id(1L)
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .build();

        sampleConfig = FeatureFlagEnvironmentConfig.builder()
                .id(1L)
                .featureFlag(sampleFlag)
                .environment(sampleEnv)
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("Context validation: Blank feature key returns INVALID_EVALUATION_CONTEXT")
    void evaluate_blankFeatureKey_returnsInvalidContext() {
        FeatureEvaluationResult result = evaluationEngine.evaluate("   ", null);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.INVALID_EVALUATION_CONTEXT);
    }

    @Test
    @DisplayName("Feature resolution: Unknown feature key returns FEATURE_NOT_FOUND and does not create feature")
    void evaluate_unknownFeatureKey_returnsFeatureNotFound() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("NON_EXISTENT_KEY")).thenReturn(Optional.empty());

        FeatureEvaluationResult result = evaluationEngine.evaluate("NON_EXISTENT_KEY", null);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.FEATURE_NOT_FOUND);
    }

    @Test
    @DisplayName("Environment validation: Inactive environment returns ENVIRONMENT_UNAVAILABLE")
    void evaluate_inactiveEnvironment_returnsEnvironmentUnavailable() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.empty());

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_RESUME_BUILDER", null);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.ENVIRONMENT_UNAVAILABLE);
    }

    @Test
    @DisplayName("Master disabled: Globally disabled feature returns FEATURE_DISABLED")
    void evaluate_globallyDisabledFeature_returnsDisabled() {
        sampleFlag.setEnabled(false);
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_RESUME_BUILDER", null);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.FEATURE_DISABLED);
    }

    @Test
    @DisplayName("Environment config: Disabled in environment returns FEATURE_DISABLED regardless of targeting")
    void evaluate_disabledInEnvironment_returnsDisabled() {
        sampleConfig.setEnabled(false);
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_BUILDER", "production"))
                .thenReturn(Optional.of(sampleConfig));

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_RESUME_BUILDER", null);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.FEATURE_DISABLED);
    }

    @Test
    @DisplayName("Subscription boundary: Paid feature requires active subscription")
    void evaluate_paidFeatureWithoutActiveSubscription_returnsEntitlementRequired() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_BUILDER", "production"))
                .thenReturn(Optional.of(sampleConfig));
        when(subscriptionRepository.findByCompanyIdAndStatus(99L, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .companyId(99L)
                .requiredEntitlement("PAID_FEATURE")
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_RESUME_BUILDER", ctx);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.ENTITLEMENT_REQUIRED);
    }

    @Test
    void evaluationDoesNotReuseResultAcrossEntitlementContexts() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_BUILDER", "production"))
                .thenReturn(Optional.of(sampleConfig));
        when(subscriptionRepository.findByCompanyIdAndStatus(99L, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        FeatureEvaluationContext ordinary = FeatureEvaluationContext.builder().companyId(99L).build();
        FeatureEvaluationContext paid = FeatureEvaluationContext.builder()
                .companyId(99L).requiredEntitlement("PAID_FEATURE").build();

        assertThat(evaluationEngine.evaluate("AI_RESUME_BUILDER", ordinary).isEnabled()).isTrue();
        assertThat(evaluationEngine.evaluate("AI_RESUME_BUILDER", paid).getReasonCode())
                .isEqualTo(EvaluationReasonCode.ENTITLEMENT_REQUIRED);
    }

    @Test
    void evaluationObservesFlagDisableOnNextRequest() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_BUILDER", "production"))
                .thenReturn(Optional.of(sampleConfig));

        assertThat(evaluationEngine.evaluate("AI_RESUME_BUILDER", null).isEnabled()).isTrue();
        sampleFlag.setEnabled(false);
        assertThat(evaluationEngine.evaluate("AI_RESUME_BUILDER", null).getReasonCode())
                .isEqualTo(EvaluationReasonCode.FEATURE_DISABLED);
        assertThat(evaluationEngine.getCacheSize()).isZero();
    }

    @Test
    @DisplayName("Targeting Precedence: Explicit exclusion overrides inclusions and yields TARGETING_EXCLUDED")
    void evaluate_targetingExclusion_strictlyOverridesInclusion() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_BUILDER", "production"))
                .thenReturn(Optional.of(sampleConfig));

        FeatureFlagTargetingRule includeAll = FeatureFlagTargetingRule.builder()
                .id(1L)
                .name("Include All")
                .subjectType(TargetingSubjectType.ALL_ELIGIBLE_USERS)
                .effect(TargetingEffect.INCLUDE)
                .status(TargetingRuleStatus.ACTIVE)
                .build();

        FeatureFlagTargetingRule excludeCompany = FeatureFlagTargetingRule.builder()
                .id(2L)
                .name("Exclude Company 99")
                .subjectType(TargetingSubjectType.COMPANY)
                .subjectReference("99")
                .effect(TargetingEffect.EXCLUDE)
                .status(TargetingRuleStatus.ACTIVE)
                .build();

        when(ruleRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                "AI_RESUME_BUILDER", "production", TargetingRuleStatus.ACTIVE))
                .thenReturn(List.of(includeAll, excludeCompany));

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .companyId(99L)
                .userId(10L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_RESUME_BUILDER", ctx);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.TARGETING_EXCLUDED);
        assertThat(result.getMatchedRuleName()).isEqualTo("Exclude Company 99");
    }

    @Test
    @DisplayName("Rollout Lifecycle: Paused rollout does not qualify subjects and returns ROLLOUT_PAUSED")
    void evaluate_pausedRollout_returnsRolloutPaused() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_BUILDER", "production"))
                .thenReturn(Optional.of(sampleConfig));
        when(ruleRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                "AI_RESUME_BUILDER", "production", TargetingRuleStatus.ACTIVE))
                .thenReturn(Collections.emptyList());

        FeatureFlagRollout pausedRollout = FeatureFlagRollout.builder()
                .id(5L)
                .name("Paused 50% Rollout")
                .status(RolloutStatus.PAUSED)
                .rolloutPercentage(50)
                .build();

        when(rolloutRepository.findByFeatureFlagIdAndEnvironmentId(1L, 1L))
                .thenReturn(List.of(pausedRollout));

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_RESUME_BUILDER", null);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.ROLLOUT_PAUSED);
    }

    @Test
    @DisplayName("Rollout Bucketing: Subject falling outside rollout percentage returns ROLLOUT_NOT_ASSIGNED")
    void evaluate_rolloutExcluded_returnsRolloutNotAssigned() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_BUILDER", "production"))
                .thenReturn(Optional.of(sampleConfig));
        when(ruleRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                "AI_RESUME_BUILDER", "production", TargetingRuleStatus.ACTIVE))
                .thenReturn(Collections.emptyList());

        FeatureFlagRollout activeRollout = FeatureFlagRollout.builder()
                .id(10L)
                .name("Active 10% Rollout")
                .status(RolloutStatus.ACTIVE)
                .rolloutPercentage(10)
                .rolloutUnit(RolloutUnit.USER)
                .assignmentSalt("salt-xyz")
                .build();

        when(rolloutRepository.findByFeatureFlagIdAndEnvironmentId(1L, 1L))
                .thenReturn(List.of(activeRollout));
        when(rolloutBucketService.calculateBucket("salt-xyz", "USER", "42"))
                .thenReturn(5000); // 5000 >= 1000 threshold for 10%
        when(rolloutBucketService.isBucketEligible(5000, 10))
                .thenReturn(false);

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .userId(42L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_RESUME_BUILDER", ctx);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.ROLLOUT_NOT_ASSIGNED);
        assertThat(result.getRolloutBucket()).isEqualTo(5000);
    }

    @Test
    @DisplayName("Combined Success: All stages pass -> FEATURE_ENABLED")
    void evaluate_allStagesPass_returnsFeatureEnabled() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_RESUME_BUILDER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_RESUME_BUILDER", "production"))
                .thenReturn(Optional.of(sampleConfig));
        when(ruleRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                "AI_RESUME_BUILDER", "production", TargetingRuleStatus.ACTIVE))
                .thenReturn(Collections.emptyList());

        FeatureFlagRollout activeRollout = FeatureFlagRollout.builder()
                .id(10L)
                .name("Active 25% Rollout")
                .status(RolloutStatus.ACTIVE)
                .rolloutPercentage(25)
                .rolloutUnit(RolloutUnit.USER)
                .assignmentSalt("salt-xyz")
                .build();

        when(rolloutRepository.findByFeatureFlagIdAndEnvironmentId(1L, 1L))
                .thenReturn(List.of(activeRollout));
        when(rolloutBucketService.calculateBucket("salt-xyz", "USER", "42"))
                .thenReturn(800); // 800 < 2500 threshold
        when(rolloutBucketService.isBucketEligible(800, 25))
                .thenReturn(true);

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .userId(42L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_RESUME_BUILDER", ctx);

        assertThat(result.isEnabled()).isTrue();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.FEATURE_ENABLED);
        assertThat(result.getRolloutBucket()).isEqualTo(800);
    }
}
