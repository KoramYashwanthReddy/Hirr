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

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyOverrideEvaluationTest {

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
                .name("AI Candidate Matcher")
                .flagKey("AI_CANDIDATE_MATCHER")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        sampleEnv = Environment.builder()
                .id(10L)
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .build();

        sampleConfig = FeatureFlagEnvironmentConfig.builder()
                .id(100L)
                .featureFlag(sampleFlag)
                .environment(sampleEnv)
                .enabled(true)
                .build();
    }

    private void setupBaseMocks() {
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_CANDIDATE_MATCHER")).thenReturn(Optional.of(sampleFlag));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("AI_CANDIDATE_MATCHER", "production"))
                .thenReturn(Optional.of(sampleConfig));
    }

    @Test
    @DisplayName("Company Override ENABLE: Enables feature even when standard targeting rules would not match")
    void evaluate_companyOverrideEnable_overridesGeneralTargeting() {
        setupBaseMocks();

        FeatureFlagTargetingRule includeRule = FeatureFlagTargetingRule.builder()
                .id(1L)
                .name("Beta Testers Only")
                .effect(TargetingEffect.INCLUDE)
                .subjectType(TargetingSubjectType.ROLE)
                .subjectReference("BETA_USER")
                .status(TargetingRuleStatus.ACTIVE)
                .build();

        when(ruleRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                "AI_CANDIDATE_MATCHER", "production", TargetingRuleStatus.ACTIVE))
                .thenReturn(List.of(includeRule));

        FeatureFlagCompanyOverride override = FeatureFlagCompanyOverride.builder()
                .id(50L)
                .overrideType(CompanyOverrideType.ENABLE)
                .status(CompanyOverrideStatus.ACTIVE)
                .reason("Enterprise pilot contract")
                .build();

        when(companyOverrideRepository.findApplicableOverrides(100L, 1L, 10L))
                .thenReturn(List.of(override));

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .companyId(100L)
                .role("RECRUITER")
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_CANDIDATE_MATCHER", ctx);

        assertThat(result.isEnabled()).isTrue();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.COMPANY_OVERRIDE_ENABLED);
        assertThat(result.getReason()).contains("Enterprise pilot contract");
    }

    @Test
    @DisplayName("Company Override DISABLE: Explicitly disables feature for company")
    void evaluate_companyOverrideDisable_disablesFeature() {
        setupBaseMocks();

        FeatureFlagCompanyOverride override = FeatureFlagCompanyOverride.builder()
                .id(51L)
                .overrideType(CompanyOverrideType.DISABLE)
                .status(CompanyOverrideStatus.ACTIVE)
                .reason("Tenant requested opt-out")
                .build();

        when(companyOverrideRepository.findApplicableOverrides(100L, 1L, 10L))
                .thenReturn(List.of(override));

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .companyId(100L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_CANDIDATE_MATCHER", ctx);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.COMPANY_OVERRIDE_DISABLED);
        assertThat(result.getReason()).contains("explicitly disabled for company");
    }

    @Test
    @DisplayName("Precedence: Global emergency disable strictly takes precedence over Company Override ENABLE")
    void evaluate_globalDisable_takesPrecedenceOverCompanyOverride() {
        sampleFlag.setEnabled(false); // Global kill-switch flipped off
        when(runtimeEnvironmentResolver.getRuntimeEnvironmentKey()).thenReturn("production");
        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(sampleEnv));
        when(featureFlagRepository.findByFlagKey("AI_CANDIDATE_MATCHER")).thenReturn(Optional.of(sampleFlag));

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .companyId(100L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_CANDIDATE_MATCHER", ctx);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.FEATURE_DISABLED);
    }

    @Test
    @DisplayName("Precedence: Targeting EXCLUDE rule strictly takes precedence over Company Override ENABLE")
    void evaluate_targetingExcludeRule_takesPrecedenceOverCompanyOverride() {
        setupBaseMocks();

        FeatureFlagTargetingRule excludeRule = FeatureFlagTargetingRule.builder()
                .id(2L)
                .name("Block specific tenant")
                .effect(TargetingEffect.EXCLUDE)
                .subjectType(TargetingSubjectType.COMPANY)
                .subjectReference("100")
                .status(TargetingRuleStatus.ACTIVE)
                .build();

        when(ruleRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                "AI_CANDIDATE_MATCHER", "production", TargetingRuleStatus.ACTIVE))
                .thenReturn(List.of(excludeRule));

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .companyId(100L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_CANDIDATE_MATCHER", ctx);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.TARGETING_EXCLUDED);
    }

    @Test
    @DisplayName("Expired Company Override does not apply and falls back to standard evaluation")
    void evaluate_expiredOverride_ignored() {
        setupBaseMocks();
        when(ruleRepository.findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
                "AI_CANDIDATE_MATCHER", "production", TargetingRuleStatus.ACTIVE))
                .thenReturn(Collections.emptyList());
        when(rolloutRepository.findByFeatureFlagIdAndEnvironmentId(1L, 10L))
                .thenReturn(Collections.emptyList());

        // Override whose expiresAt is in the past
        FeatureFlagCompanyOverride expiredOverride = FeatureFlagCompanyOverride.builder()
                .id(52L)
                .overrideType(CompanyOverrideType.DISABLE)
                .status(CompanyOverrideStatus.EXPIRED)
                .expiresAt(Instant.now().minusSeconds(3600))
                .build();

        when(companyOverrideRepository.findApplicableOverrides(100L, 1L, 10L))
                .thenReturn(List.of(expiredOverride));

        FeatureEvaluationContext ctx = FeatureEvaluationContext.builder()
                .companyId(100L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("AI_CANDIDATE_MATCHER", ctx);

        // Falls back to default enabled
        assertThat(result.isEnabled()).isTrue();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.FEATURE_ENABLED);
    }
}
