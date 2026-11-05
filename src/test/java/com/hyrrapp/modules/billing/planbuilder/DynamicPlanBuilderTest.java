package com.hyrrapp.modules.billing.planbuilder;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.catalog.*;
import com.hyrrapp.modules.billing.catalog.dto.FeatureCatalogDto;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.planbuilder.dto.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DynamicPlanBuilderTest {

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanCapabilityRepository capabilityRepository;

    @Mock
    private SubscriptionFeatureCatalogService catalogService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Spy
    private FeatureDependencyValidationEngine dependencyEngine = new FeatureDependencyValidationEngine(new ObjectMapper());

    @InjectMocks
    private DynamicPlanBuilderServiceImpl planBuilderService;

    private SubscriptionPlanEntity sampleFreePlan;
    private SubscriptionPlanEntity samplePremiumPlan;
    private FeatureCatalogDto catalogAuthFeature;
    private FeatureCatalogDto catalogSubmissionFeature;
    private FeatureCatalogDto catalogAnalyticsFeature;

    @BeforeEach
    void setUp() {
        sampleFreePlan = SubscriptionPlanEntity.builder()
                .id(7L)
                .code("basic-500")
                .name("Basic")
                .description("Free individual candidate tier")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .price(BigDecimal.ZERO)
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .displayOrder(1)
                .currentVersionNumber(1)
                .version(0L)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        samplePremiumPlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("preimium-658")
                .name("Preimium")
                .description("Premium individual candidate tier")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("299.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .displayOrder(2)
                .currentVersionNumber(1)
                .version(0L)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        catalogAuthFeature = FeatureCatalogDto.builder()
                .id(1L)
                .featureKey("platform.auth.basic")
                .displayName("Standard Authentication")
                .category(FeatureCategory.CORE_PLATFORM)
                .classification(FeatureClassification.MANDATORY_PLATFORM)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.ALL)
                .isMandatory(true)
                .dependencies(Collections.emptyList())
                .defaultConfigJson("{\"enabled\":true}")
                .status(FeatureStatus.ACTIVE)
                .build();

        catalogSubmissionFeature = FeatureCatalogDto.builder()
                .id(2L)
                .featureKey("candidate.applications.submission")
                .displayName("Application Submissions")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .isMandatory(false)
                .dependencies(List.of("platform.auth.basic"))
                .configSchemaJson("{\"type\":\"integer\",\"minimum\":1,\"maximum\":1000,\"allowUnlimited\":true}")
                .defaultConfigJson("{\"limit\":25,\"isUnlimited\":false}")
                .usageMetricKey("candidate.applications.total_submitted")
                .usageMetricUnit("applications")
                .status(FeatureStatus.ACTIVE)
                .build();

        catalogAnalyticsFeature = FeatureCatalogDto.builder()
                .id(3L)
                .featureKey("candidate.career.analytics")
                .displayName("Career Analytics")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .isMandatory(false)
                .dependencies(List.of("candidate.applications.submission"))
                .defaultConfigJson("{\"enabled\":true}")
                .status(FeatureStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Should retrieve manageable plans sorted with capability count")
    void testGetManageablePlans() {
        when(planRepository.findByAudience(PlanAudience.INDIVIDUAL_USER))
                .thenReturn(new ArrayList<>(List.of(sampleFreePlan, samplePremiumPlan)));

        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(7L))
                .thenReturn(List.of(
                        PlanCapabilityEntity.builder().isIncluded(true).build(),
                        PlanCapabilityEntity.builder().isIncluded(true).build()
                ));
        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(10L))
                .thenReturn(List.of(
                        PlanCapabilityEntity.builder().isIncluded(true).build(),
                        PlanCapabilityEntity.builder().isIncluded(true).build(),
                        PlanCapabilityEntity.builder().isIncluded(true).build()
                ));

        List<PlanSummaryDto> summaries = planBuilderService.getManageablePlans(PlanAudience.INDIVIDUAL_USER);

        assertThat(summaries).hasSize(2);
        assertThat(summaries.get(0).getCode()).isEqualTo("basic-500");
        assertThat(summaries.get(0).getFeatureCount()).isEqualTo(2);
        assertThat(summaries.get(1).getCode()).isEqualTo("preimium-658");
        assertThat(summaries.get(1).getFeatureCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should load dynamic plan configuration merging catalog with existing capabilities")
    void testGetPlanConfiguration() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(sampleFreePlan));
        when(catalogService.listFeatures(isNull(), eq(FeatureAudience.INDIVIDUAL_USER), isNull(), eq(FeatureStatus.ACTIVE), isNull()))
                .thenReturn(List.of(catalogAuthFeature, catalogSubmissionFeature));

        PlanCapabilityEntity savedAuthCap = PlanCapabilityEntity.builder()
                .featureCode("platform.auth.basic")
                .isIncluded(true)
                .booleanValue(true)
                .build();
        PlanCapabilityEntity savedSubCap = PlanCapabilityEntity.builder()
                .featureCode("candidate.applications.submission")
                .isIncluded(true)
                .numericLimit(1L)
                .isUnlimited(false)
                .build();

        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(7L))
                .thenReturn(List.of(savedAuthCap, savedSubCap));

        PlanConfigurationDto config = planBuilderService.getPlanConfiguration(7L);

        assertThat(config).isNotNull();
        assertThat(config.getPlanCode()).isEqualTo("basic-500");
        assertThat(config.getFeatures()).hasSize(2);

        PlanFeatureConfigurationItemDto subItem = config.getFeatures().stream()
                .filter(f -> f.getFeatureKey().equals("candidate.applications.submission"))
                .findFirst().orElseThrow();
        assertThat(subItem.getEnabled()).isTrue();
        assertThat(subItem.getNumericLimit()).isEqualTo(1L);
        assertThat(subItem.getIsUnlimited()).isFalse();
    }

    @Test
    @DisplayName("Should guard mandatory platform features from being disabled during review and save")
    void testMandatoryFeatureProtection() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(sampleFreePlan));
        when(catalogService.listFeatures(isNull(), eq(FeatureAudience.INDIVIDUAL_USER), isNull(), eq(FeatureStatus.ACTIVE), isNull()))
                .thenReturn(List.of(catalogAuthFeature, catalogSubmissionFeature));
        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(7L))
                .thenReturn(List.of(
                        PlanCapabilityEntity.builder().featureCode("platform.auth.basic").isIncluded(true).build(),
                        PlanCapabilityEntity.builder().featureCode("candidate.applications.submission").isIncluded(true).numericLimit(1L).build()
                ));

        // Propose disabling mandatory platform auth feature
        PlanFeatureConfigurationItemDto disabledAuth = PlanFeatureConfigurationItemDto.builder()
                .featureKey("platform.auth.basic")
                .enabled(false)
                .build();

        SavePlanConfigurationRequest req = SavePlanConfigurationRequest.builder()
                .planId(7L)
                .version(0L)
                .features(List.of(disabledAuth))
                .build();

        PlanConfigurationReviewDto review = planBuilderService.reviewConfigurationChanges(7L, req);

        assertThat(review.getValidationErrors()).anyMatch(err -> err.contains("Cannot disable mandatory platform capability"));

        // Attempting to save should throw BadRequestException
        assertThatThrownBy(() -> planBuilderService.savePlanConfiguration(req, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot disable mandatory platform capability");
    }

    @Test
    @DisplayName("Should detect unsatisfied dependencies when a dependent feature is enabled without prerequisite")
    void testDependencySatisfactionValidation() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(sampleFreePlan));
        when(catalogService.listFeatures(isNull(), eq(FeatureAudience.INDIVIDUAL_USER), isNull(), eq(FeatureStatus.ACTIVE), isNull()))
                .thenReturn(List.of(catalogAuthFeature, catalogSubmissionFeature, catalogAnalyticsFeature));
        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(7L))
                .thenReturn(Collections.emptyList());

        // Enabling career analytics, but disabling application submissions prerequisite
        PlanFeatureConfigurationItemDto authItem = PlanFeatureConfigurationItemDto.builder()
                .featureKey("platform.auth.basic")
                .enabled(true)
                .build();
        PlanFeatureConfigurationItemDto subItem = PlanFeatureConfigurationItemDto.builder()
                .featureKey("candidate.applications.submission")
                .enabled(false)
                .build();
        PlanFeatureConfigurationItemDto analyticsItem = PlanFeatureConfigurationItemDto.builder()
                .featureKey("candidate.career.analytics")
                .enabled(true)
                .build();

        SavePlanConfigurationRequest req = SavePlanConfigurationRequest.builder()
                .planId(7L)
                .version(0L)
                .features(List.of(authItem, subItem, analyticsItem))
                .build();

        PlanConfigurationReviewDto review = planBuilderService.reviewConfigurationChanges(7L, req);

        assertThat(review.getValidationErrors()).anyMatch(err -> err.contains("requires dependency 'candidate.applications.submission' to be enabled"));
    }

    @Test
    @DisplayName("Should validate numeric quota bounds (minimum, maximum, unlimited constraint)")
    void testNumericQuotaValidation() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(sampleFreePlan));
        when(catalogService.listFeatures(isNull(), eq(FeatureAudience.INDIVIDUAL_USER), isNull(), eq(FeatureStatus.ACTIVE), isNull()))
                .thenReturn(List.of(catalogAuthFeature, catalogSubmissionFeature));
        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(7L))
                .thenReturn(Collections.emptyList());

        PlanFeatureConfigurationItemDto authItem = PlanFeatureConfigurationItemDto.builder()
                .featureKey("platform.auth.basic")
                .enabled(true)
                .build();

        // Limit = 5000 exceeds maximum = 1000 in schema
        PlanFeatureConfigurationItemDto outOfBounds = PlanFeatureConfigurationItemDto.builder()
                .featureKey("candidate.applications.submission")
                .enabled(true)
                .numericLimit(5000L)
                .isUnlimited(false)
                .configSchemaJson(catalogSubmissionFeature.getConfigSchemaJson())
                .build();

        SavePlanConfigurationRequest req = SavePlanConfigurationRequest.builder()
                .planId(7L)
                .version(0L)
                .features(List.of(authItem, outOfBounds))
                .build();

        PlanConfigurationReviewDto review = planBuilderService.reviewConfigurationChanges(7L, req);
        assertThat(review.getValidationErrors()).anyMatch(err -> err.contains("exceeds maximum allowed (1000)"));
    }

    @Test
    @DisplayName("Should detect optimistic locking conflict when configuration version does not match")
    void testOptimisticLockingConflict() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(sampleFreePlan)); // plan version is 0

        SavePlanConfigurationRequest staleReq = SavePlanConfigurationRequest.builder()
                .planId(7L)
                .version(5L) // Version mismatch
                .features(Collections.emptyList())
                .build();

        assertThatThrownBy(() -> planBuilderService.savePlanConfiguration(staleReq, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Plan configuration conflict: Plan has been modified by another administrator");
    }

    @Test
    @DisplayName("Should save plan configuration atomically and update capabilities and plan snapshot")
    void testSavePlanConfigurationAtomic() {
        when(planRepository.findById(10L)).thenReturn(Optional.of(samplePremiumPlan));
        when(catalogService.listFeatures(isNull(), eq(FeatureAudience.INDIVIDUAL_USER), isNull(), eq(FeatureStatus.ACTIVE), isNull()))
                .thenReturn(List.of(catalogAuthFeature, catalogSubmissionFeature));
        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(10L))
                .thenReturn(new ArrayList<>());
        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(eq(10L), anyString()))
                .thenReturn(Optional.empty());
        when(planRepository.save(any(SubscriptionPlanEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        PlanFeatureConfigurationItemDto authItem = PlanFeatureConfigurationItemDto.builder()
                .featureKey("platform.auth.basic")
                .displayName("Standard Authentication")
                .entitlementType(EntitlementType.BOOLEAN)
                .enabled(true)
                .build();

        PlanFeatureConfigurationItemDto subItem = PlanFeatureConfigurationItemDto.builder()
                .featureKey("candidate.applications.submission")
                .displayName("Application Submissions")
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .configSchemaJson(catalogSubmissionFeature.getConfigSchemaJson())
                .enabled(true)
                .numericLimit(50L)
                .isUnlimited(false)
                .build();

        SavePlanConfigurationRequest req = SavePlanConfigurationRequest.builder()
                .planId(10L)
                .version(0L)
                .features(List.of(authItem, subItem))
                .build();

        PlanConfigurationDto result = planBuilderService.savePlanConfiguration(req, "superadmin@hyrrapp.com");

        assertThat(result).isNotNull();
        verify(capabilityRepository, atLeast(2)).save(any(PlanCapabilityEntity.class));
        verify(planRepository).save(any(SubscriptionPlanEntity.class));
    }

    @Test
    @DisplayName("Should generate side-by-side plan comparison matrix highlighting differences")
    void testComparePlans() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(sampleFreePlan));
        when(planRepository.findById(10L)).thenReturn(Optional.of(samplePremiumPlan));

        when(catalogService.listFeatures(isNull(), eq(FeatureAudience.INDIVIDUAL_USER), isNull(), eq(FeatureStatus.ACTIVE), isNull()))
                .thenReturn(List.of(catalogAuthFeature, catalogSubmissionFeature));

        // Free plan capabilities: limit = 1
        PlanCapabilityEntity freeSub = PlanCapabilityEntity.builder()
                .featureCode("candidate.applications.submission")
                .isIncluded(true)
                .numericLimit(1L)
                .isUnlimited(false)
                .build();
        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(7L))
                .thenReturn(List.of(freeSub));

        // Premium plan capabilities: limit = 50
        PlanCapabilityEntity premSub = PlanCapabilityEntity.builder()
                .featureCode("candidate.applications.submission")
                .isIncluded(true)
                .numericLimit(50L)
                .isUnlimited(false)
                .build();
        when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(10L))
                .thenReturn(List.of(premSub));

        PlanComparisonDto comparison = planBuilderService.comparePlans(7L, 10L);

        assertThat(comparison).isNotNull();
        assertThat(comparison.getPlanA().getCode()).isEqualTo("basic-500");
        assertThat(comparison.getPlanB().getCode()).isEqualTo("preimium-658");

        PlanComparisonDto.PlanComparisonItemDto subComp = comparison.getComparisonItems().stream()
                .filter(i -> i.getFeatureKey().equals("candidate.applications.submission"))
                .findFirst().orElseThrow();

        assertThat(subComp.isIdentical()).isFalse();
        assertThat(subComp.getPlanALimit()).isEqualTo(1L);
        assertThat(subComp.getPlanBLimit()).isEqualTo(50L);
    }
}
