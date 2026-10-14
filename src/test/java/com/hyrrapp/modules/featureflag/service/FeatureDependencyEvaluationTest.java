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
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FeatureDependencyEvaluationTest {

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
    private FeatureFlag flagA;
    private FeatureFlag flagB;
    private FeatureFlag flagC;

    private FeatureFlagEnvironmentConfig configA;
    private FeatureFlagEnvironmentConfig configB;
    private FeatureFlagEnvironmentConfig configC;

    @BeforeEach
    void setUp() {
        productionEnv = Environment.builder()
                .id(1L)
                .key("production")
                .name("Production")
                .status(EnvironmentStatus.ACTIVE)
                .build();

        flagA = FeatureFlag.builder()
                .id(10L)
                .flagKey("FLAG_A")
                .name("Feature A")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        flagB = FeatureFlag.builder()
                .id(20L)
                .flagKey("FLAG_B")
                .name("Feature B")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        flagC = FeatureFlag.builder()
                .id(30L)
                .flagKey("FLAG_C")
                .name("Feature C")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        configA = FeatureFlagEnvironmentConfig.builder()
                .id(100L)
                .featureFlag(flagA)
                .environment(productionEnv)
                .enabled(true)
                .build();

        configB = FeatureFlagEnvironmentConfig.builder()
                .id(200L)
                .featureFlag(flagB)
                .environment(productionEnv)
                .enabled(true)
                .build();

        configC = FeatureFlagEnvironmentConfig.builder()
                .id(300L)
                .featureFlag(flagC)
                .environment(productionEnv)
                .enabled(true)
                .build();

        when(environmentRepository.findByKey("production")).thenReturn(Optional.of(productionEnv));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("FLAG_A", "production")).thenAnswer(inv -> Optional.of(configA));
        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("FLAG_B", "production")).thenAnswer(inv -> Optional.of(configB));
    }

    @Test
    @DisplayName("Flag A evaluates as ENABLED when its required dependency Flag B evaluates as ENABLED")
    void shouldEvaluateEnabledWhenAllDependenciesEnabled() {
        when(featureFlagRepository.findByFlagKey("FLAG_A")).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findByFlagKey("FLAG_B")).thenReturn(Optional.of(flagB));

        FeatureFlagDependency depAtoB = FeatureFlagDependency.builder()
                .id(1L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();

        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(10L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(depAtoB));
        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(20L, DependencyStatus.ACTIVE))
                .thenReturn(Collections.emptyList());

        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .environmentKey("production")
                .companyId(101L)
                .userId(501L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("FLAG_A", context);

        assertThat(result.isEnabled()).isTrue();
        assertThat(result.getFeatureKey()).isEqualTo("FLAG_A");
        assertThat(result.getEnvironmentKey()).isEqualTo("production");
    }

    @Test
    @DisplayName("Flag A evaluates as DISABLED (DEPENDENCY_DISABLED) when required dependency Flag B is disabled in environment")
    void shouldEvaluateDisabledWhenRequiredDependencyIsDisabled() {
        configB.setEnabled(false); // Flag B is disabled in production

        when(featureFlagRepository.findByFlagKey("FLAG_A")).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findByFlagKey("FLAG_B")).thenReturn(Optional.of(flagB));

        FeatureFlagDependency depAtoB = FeatureFlagDependency.builder()
                .id(1L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();

        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(10L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(depAtoB));

        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .environmentKey("production")
                .companyId(101L)
                .userId(501L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("FLAG_A", context);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.DEPENDENCY_DISABLED);
        assertThat(result.getReason()).contains("FLAG_B");
    }

    @Test
    @DisplayName("Flag A evaluates as DISABLED (AND semantics) when one of multiple dependencies is disabled")
    void shouldEvaluateDisabledWhenOneOfMultipleDependenciesDisabled() {
        // Flag A depends on Flag B and Flag C.
        // Flag B is enabled; Flag C is disabled globally.
        flagC.setEnabled(false);

        when(configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey("FLAG_C", "production")).thenReturn(Optional.of(configC));
        when(featureFlagRepository.findByFlagKey("FLAG_A")).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findByFlagKey("FLAG_B")).thenReturn(Optional.of(flagB));
        when(featureFlagRepository.findByFlagKey("FLAG_C")).thenReturn(Optional.of(flagC));

        FeatureFlagDependency depAtoB = FeatureFlagDependency.builder()
                .id(1L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();

        FeatureFlagDependency depAtoC = FeatureFlagDependency.builder()
                .id(2L)
                .dependentFlag(flagA)
                .requiredFlag(flagC)
                .status(DependencyStatus.ACTIVE)
                .build();

        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(10L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(depAtoB, depAtoC));
        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(20L, DependencyStatus.ACTIVE))
                .thenReturn(Collections.emptyList());

        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .environmentKey("production")
                .companyId(101L)
                .userId(501L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("FLAG_A", context);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.DEPENDENCY_DISABLED);
        assertThat(result.getReason()).contains("FLAG_C");
    }

    @Test
    @DisplayName("Flag A evaluates as DISABLED when required dependency is ARCHIVED")
    void shouldEvaluateDisabledWhenRequiredDependencyArchived() {
        flagB.setStatus(FeatureFlagStatus.ARCHIVED);

        when(featureFlagRepository.findByFlagKey("FLAG_A")).thenReturn(Optional.of(flagA));

        FeatureFlagDependency depAtoB = FeatureFlagDependency.builder()
                .id(1L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();

        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(10L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(depAtoB));

        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .environmentKey("production")
                .companyId(101L)
                .userId(501L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("FLAG_A", context);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.DEPENDENCY_DISABLED);
        assertThat(result.getReason()).contains("archived");
    }

    @Test
    @DisplayName("Evaluate returns DEPENDENCY_CYCLE_DETECTED when runtime dependency loop exists")
    void shouldDetectRuntimeDependencyCycle() {
        // Flag A depends on Flag B, Flag B depends on Flag A
        when(featureFlagRepository.findByFlagKey("FLAG_A")).thenReturn(Optional.of(flagA));
        when(featureFlagRepository.findByFlagKey("FLAG_B")).thenReturn(Optional.of(flagB));

        FeatureFlagDependency depAtoB = FeatureFlagDependency.builder()
                .id(1L)
                .dependentFlag(flagA)
                .requiredFlag(flagB)
                .status(DependencyStatus.ACTIVE)
                .build();

        FeatureFlagDependency depBtoA = FeatureFlagDependency.builder()
                .id(2L)
                .dependentFlag(flagB)
                .requiredFlag(flagA)
                .status(DependencyStatus.ACTIVE)
                .build();

        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(10L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(depAtoB));
        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(20L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(depBtoA));

        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .environmentKey("production")
                .companyId(101L)
                .userId(501L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("FLAG_A", context);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.DEPENDENCY_DISABLED);
        assertThat(result.getReason()).contains("DEPENDENCY_CYCLE_DETECTED");
    }

    @Test
    @DisplayName("Evaluate returns DEPENDENCY_CONFIGURATION_INVALID when required flag entity reference is missing")
    void shouldHandleMissingRequiredFlagReference() {
        when(featureFlagRepository.findByFlagKey("FLAG_A")).thenReturn(Optional.of(flagA));

        FeatureFlagDependency invalidDep = FeatureFlagDependency.builder()
                .id(99L)
                .dependentFlag(flagA)
                .requiredFlag(null)
                .status(DependencyStatus.ACTIVE)
                .build();

        when(dependencyRepository.findActiveDependenciesWithRequiredFlag(10L, DependencyStatus.ACTIVE))
                .thenReturn(List.of(invalidDep));

        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .environmentKey("production")
                .companyId(101L)
                .userId(501L)
                .build();

        FeatureEvaluationResult result = evaluationEngine.evaluate("FLAG_A", context);

        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getReasonCode()).isEqualTo(EvaluationReasonCode.DEPENDENCY_CONFIGURATION_INVALID);
    }
}
