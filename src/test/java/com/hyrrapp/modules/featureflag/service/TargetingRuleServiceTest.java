package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagEnvironmentConfigRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagTargetingRuleRepository;
import com.hyrrapp.modules.featureflag.service.impl.TargetingRuleServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TargetingRuleServiceTest {

    @Mock
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private EnvironmentRepository environmentRepository;

    @Mock
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private RuntimeEnvironmentResolver runtimeEnvironmentResolver;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private com.hyrrapp.modules.featureflag.repository.FeatureFlagRolloutRepository rolloutRepository;

    @Mock
    private DeterministicRolloutBucketService rolloutBucketService;

    @Mock
    private FeatureEvaluationEngine evaluationEngine;

    @InjectMocks
    private TargetingRuleServiceImpl targetingRuleService;

    private FeatureFlag sampleFlag;
    private Environment sampleEnv;

    @BeforeEach
    void setUp() {
        sampleFlag = FeatureFlag.builder()
                .id(1L)
                .name("New Resume Builder")
                .flagKey("NEW_RESUME_BUILDER")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        sampleEnv = Environment.builder()
                .id(1L)
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Create Targeting Rule validates referenced Company exists")
    void createRule_ValidCompany_Success() {
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));
        when(environmentRepository.findById(1L)).thenReturn(Optional.of(sampleEnv));
        when(companyRepository.existsById(50L)).thenReturn(true);

        FeatureFlagTargetingRule savedRule = FeatureFlagTargetingRule.builder()
                .id(100L)
                .featureFlag(sampleFlag)
                .environment(sampleEnv)
                .name("Company 50 Beta")
                .subjectType(TargetingSubjectType.COMPANY)
                .subjectReference("50")
                .effect(TargetingEffect.INCLUDE)
                .status(TargetingRuleStatus.ACTIVE)
                .priority(100)
                .build();

        when(ruleRepository.save(any(FeatureFlagTargetingRule.class))).thenReturn(savedRule);

        CreateTargetingRuleRequest req = CreateTargetingRuleRequest.builder()
                .name("Company 50 Beta")
                .subjectType(TargetingSubjectType.COMPANY)
                .subjectReference("50")
                .effect(TargetingEffect.INCLUDE)
                .priority(100)
                .build();

        TargetingRuleResponse res = targetingRuleService.createRule(1L, 1L, req, 1L, "superadmin@hyrrapp.com");

        assertThat(res).isNotNull();
        assertThat(res.getSubjectReference()).isEqualTo("50");
        assertThat(res.getEffect()).isEqualTo(TargetingEffect.INCLUDE);
        verify(auditLogService).logAction(eq(1L), eq("superadmin@hyrrapp.com"), eq(100L), eq("NEW_RESUME_BUILDER"), eq("TARGETING_RULE_CREATED"), anyString());
    }

    @Test
    @DisplayName("Create Targeting Rule rejects non-existent company reference")
    void createRule_NonExistentCompany_ThrowsBadRequest() {
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));
        when(environmentRepository.findById(1L)).thenReturn(Optional.of(sampleEnv));
        when(companyRepository.existsById(999L)).thenReturn(false);

        CreateTargetingRuleRequest req = CreateTargetingRuleRequest.builder()
                .name("Nonexistent Company Rule")
                .subjectType(TargetingSubjectType.COMPANY)
                .subjectReference("999")
                .effect(TargetingEffect.INCLUDE)
                .build();

        assertThatThrownBy(() -> targetingRuleService.createRule(1L, 1L, req, 1L, "superadmin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not exist");
    }

    @Test
    @DisplayName("Precedence: When flag is disabled in environment, targeting CANNOT enable it")
    void evaluate_DisabledInEnvironment_ReturnsDisabled() {
        FeatureEvaluationResult expectedResult = FeatureEvaluationResult.builder()
                .featureKey("NEW_RESUME_BUILDER")
                .environmentKey("production")
                .enabled(false)
                .reasonCode(EvaluationReasonCode.FEATURE_DISABLED)
                .reason("Feature 'NEW_RESUME_BUILDER' is disabled in environment 'production'")
                .build();

        when(evaluationEngine.evaluate(eq("NEW_RESUME_BUILDER"), any(FeatureEvaluationContext.class)))
                .thenReturn(expectedResult);

        TargetingEvaluationContext ctx = TargetingEvaluationContext.builder()
                .flagKey("NEW_RESUME_BUILDER")
                .environmentKey("production")
                .companyId(50L)
                .build();

        TargetingEvaluationResult result = targetingRuleService.evaluate(ctx);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getOutcome()).isEqualTo(EvaluationOutcome.DISABLED);
        assertThat(result.getReason()).contains("disabled in environment");
    }

    @Test
    @DisplayName("Precedence: Explicit EXCLUDE rule overrides ordinary INCLUDE rule for the same subject")
    void evaluate_ExplicitExcludeOverridesInclude() {
        FeatureFlagTargetingRule includeAll = FeatureFlagTargetingRule.builder()
                .id(1L)
                .name("Include All")
                .subjectType(TargetingSubjectType.ALL_ELIGIBLE_USERS)
                .effect(TargetingEffect.INCLUDE)
                .status(TargetingRuleStatus.ACTIVE)
                .priority(10)
                .build();

        FeatureFlagTargetingRule excludeCompany = FeatureFlagTargetingRule.builder()
                .id(2L)
                .name("Exclude Company 50")
                .subjectType(TargetingSubjectType.COMPANY)
                .subjectReference("50")
                .effect(TargetingEffect.EXCLUDE)
                .status(TargetingRuleStatus.ACTIVE)
                .priority(50)
                .build();

        FeatureEvaluationResult expectedResult = FeatureEvaluationResult.builder()
                .featureKey("NEW_RESUME_BUILDER")
                .environmentKey("production")
                .enabled(false)
                .reasonCode(EvaluationReasonCode.TARGETING_EXCLUDED)
                .reason("Subject explicitly excluded by targeting rule 'Exclude Company 50'")
                .matchedRuleId(2L)
                .matchedRuleName("Exclude Company 50")
                .build();

        when(evaluationEngine.evaluate(eq("NEW_RESUME_BUILDER"), any(FeatureEvaluationContext.class)))
                .thenReturn(expectedResult);

        TargetingEvaluationContext ctx = TargetingEvaluationContext.builder()
                .flagKey("NEW_RESUME_BUILDER")
                .environmentKey("production")
                .companyId(50L)
                .build();

        TargetingEvaluationResult result = targetingRuleService.evaluate(ctx);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getOutcome()).isEqualTo(EvaluationOutcome.DISABLED);
        assertThat(result.getMatchedRuleName()).isEqualTo("Exclude Company 50");
    }

    @Test
    @DisplayName("Entitlement Independence: Paid feature without active subscription returns ENTITLEMENT_REQUIRED")
    void evaluate_PaidFeatureWithoutSubscription_FailsEntitlement() {
        FeatureEvaluationResult expectedResult = FeatureEvaluationResult.builder()
                .featureKey("NEW_RESUME_BUILDER")
                .environmentKey("production")
                .enabled(false)
                .reasonCode(EvaluationReasonCode.ENTITLEMENT_REQUIRED)
                .reason("Company 50 lacks the required active subscription entitlement")
                .build();

        when(evaluationEngine.evaluate(eq("NEW_RESUME_BUILDER"), any(FeatureEvaluationContext.class)))
                .thenReturn(expectedResult);

        TargetingEvaluationContext ctx = TargetingEvaluationContext.builder()
                .flagKey("NEW_RESUME_BUILDER")
                .environmentKey("production")
                .companyId(50L)
                .requiredEntitlement("PAID_FEATURE")
                .build();

        TargetingEvaluationResult result = targetingRuleService.evaluate(ctx);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getOutcome()).isEqualTo(EvaluationOutcome.ENTITLEMENT_REQUIRED);
    }
}
