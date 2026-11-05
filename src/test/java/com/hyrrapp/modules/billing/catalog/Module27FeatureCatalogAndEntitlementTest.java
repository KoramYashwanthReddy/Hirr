package com.hyrrapp.modules.billing.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.catalog.dto.*;
import com.hyrrapp.modules.billing.dto.contract.FeatureEntitlementDetailDto;
import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.metering.UsageMetricRepository;
import com.hyrrapp.modules.billing.planbuilder.DynamicPlanBuilderServiceImpl;
import com.hyrrapp.modules.billing.planbuilder.dto.PlanConfigurationReviewDto;
import com.hyrrapp.modules.billing.planbuilder.dto.PlanFeatureConfigurationItemDto;
import com.hyrrapp.modules.billing.planbuilder.dto.SavePlanConfigurationRequest;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.impl.RecruitmentEntitlementEvaluationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Module 27 - Feature Catalog and Entitlement Service, Dynamic Checkbox-Based Plan Builder & Dependency Rules
 * Comprehensive Unit and Integration Test Suite.
 */
@ExtendWith(MockitoExtension.class)
class Module27FeatureCatalogAndEntitlementTest {

    @Mock
    private FeatureCatalogEntryRepository catalogRepository;

    @Mock
    private UsageMetricRepository usageMetricRepository;

    @Mock
    private PlanCapabilityRepository capabilityRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    private FeatureDependencyValidationEngine dependencyEngine;
    private SubscriptionFeatureCatalogServiceImpl catalogService;
    private DynamicPlanBuilderServiceImpl planBuilderService;
    private RecruitmentEntitlementEvaluationServiceImpl entitlementEvaluationService;

    // Canonical Recruitment Features
    private FeatureCatalogEntryEntity appPipelineFeature;
    private FeatureCatalogEntryEntity advancedScreeningFeature;
    private FeatureCatalogEntryEntity interviewSchedulingFeature;
    private FeatureCatalogEntryEntity scorecardsFeature;
    private FeatureCatalogEntryEntity hiringDecisionsFeature;
    private FeatureCatalogEntryEntity offerManagementFeature;
    private FeatureCatalogEntryEntity messagingFeature;
    private FeatureCatalogEntryEntity analyticsFeature;
    private List<FeatureCatalogEntryEntity> allRecruitmentFeatures;
    private Map<String, FeatureCatalogDto> catalogDtoMap;

    @BeforeEach
    void setUp() {
        dependencyEngine = new FeatureDependencyValidationEngine(objectMapper);
        catalogService = new SubscriptionFeatureCatalogServiceImpl(catalogRepository, usageMetricRepository, objectMapper);
        planBuilderService = new DynamicPlanBuilderServiceImpl(planRepository, capabilityRepository, catalogService, dependencyEngine, objectMapper);
        entitlementEvaluationService = new RecruitmentEntitlementEvaluationServiceImpl(
                subscriptionRepository,
                planRepository,
                capabilityRepository,
                catalogRepository,
                dependencyEngine,
                objectMapper
        );

        // Setup 8 Canonical Recruitment Features
        appPipelineFeature = FeatureCatalogEntryEntity.builder()
                .id(101L)
                .featureKey("APPLICATION_PIPELINE")
                .displayName("Candidate Application Pipeline")
                .description("Core recruitment pipeline")
                .category(FeatureCategory.APPLICATION_MANAGEMENT)
                .classification(FeatureClassification.CORE)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.COMPANY)
                .isMandatory(true)
                .dependenciesJson("[]")
                .incompatibilitiesJson("[]")
                .supportedPlansJson("[\"FREE\",\"STARTER\",\"PRO\",\"ENTERPRISE\"]")
                .build();

        advancedScreeningFeature = FeatureCatalogEntryEntity.builder()
                .id(102L)
                .featureKey("ADVANCED_SCREENING")
                .displayName("Candidate Screening")
                .category(FeatureCategory.SCREENING)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.COMPANY)
                .dependenciesJson("[\"APPLICATION_PIPELINE\"]")
                .incompatibilitiesJson("[]")
                .supportedPlansJson("[\"PRO\",\"ENTERPRISE\"]")
                .build();

        interviewSchedulingFeature = FeatureCatalogEntryEntity.builder()
                .id(103L)
                .featureKey("INTERVIEW_SCHEDULING")
                .displayName("Interviews & Scheduling")
                .category(FeatureCategory.INTERVIEWS)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.COMPANY)
                .defaultConfigJson("{\"limit\":50,\"isUnlimited\":false}")
                .dependenciesJson("[\"APPLICATION_PIPELINE\"]")
                .incompatibilitiesJson("[]")
                .supportedPlansJson("[\"STARTER\",\"PRO\",\"ENTERPRISE\"]")
                .build();

        scorecardsFeature = FeatureCatalogEntryEntity.builder()
                .id(104L)
                .featureKey("INTERVIEW_EVALUATION_SCORECARDS")
                .displayName("Candidate Evaluations & Scorecards")
                .category(FeatureCategory.EVALUATIONS)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.COMPANY)
                .dependenciesJson("[\"INTERVIEW_SCHEDULING\"]")
                .incompatibilitiesJson("[]")
                .supportedPlansJson("[\"PRO\",\"ENTERPRISE\"]")
                .build();

        hiringDecisionsFeature = FeatureCatalogEntryEntity.builder()
                .id(105L)
                .featureKey("HIRING_DECISION_WORKFLOW")
                .displayName("Hiring Decision Approvals")
                .category(FeatureCategory.HIRING_DECISIONS)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.COMPANY)
                .dependenciesJson("[\"INTERVIEW_EVALUATION_SCORECARDS\"]")
                .incompatibilitiesJson("[]")
                .supportedPlansJson("[\"PRO\",\"ENTERPRISE\"]")
                .build();

        offerManagementFeature = FeatureCatalogEntryEntity.builder()
                .id(106L)
                .featureKey("OFFER_MANAGEMENT")
                .displayName("Offer Letters & Management")
                .category(FeatureCategory.OFFERS)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.COMPANY)
                .dependenciesJson("[\"HIRING_DECISION_WORKFLOW\"]")
                .incompatibilitiesJson("[]")
                .supportedPlansJson("[\"ENTERPRISE\"]")
                .build();

        messagingFeature = FeatureCatalogEntryEntity.builder()
                .id(107L)
                .featureKey("CANDIDATE_RECRUITER_MESSAGING")
                .displayName("Candidate & Recruiter Messaging")
                .category(FeatureCategory.COMMUNICATIONS)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.BOOLEAN)
                .audience(FeatureAudience.COMPANY)
                .dependenciesJson("[\"APPLICATION_PIPELINE\"]")
                .incompatibilitiesJson("[]")
                .supportedPlansJson("[\"STARTER\",\"PRO\",\"ENTERPRISE\"]")
                .build();

        analyticsFeature = FeatureCatalogEntryEntity.builder()
                .id(108L)
                .featureKey("RECRUITMENT_ANALYTICS")
                .displayName("Recruitment Metrics & Pipeline Analytics")
                .category(FeatureCategory.RECRUITMENT_ANALYTICS)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.STRUCTURED_CONFIG)
                .audience(FeatureAudience.COMPANY)
                .defaultConfigJson("{\"dashboardLevel\":\"advanced\",\"exportEnabled\":true}")
                .dependenciesJson("[\"APPLICATION_PIPELINE\"]")
                .incompatibilitiesJson("[]")
                .supportedPlansJson("[\"PRO\",\"ENTERPRISE\"]")
                .build();

        allRecruitmentFeatures = List.of(
                appPipelineFeature,
                advancedScreeningFeature,
                interviewSchedulingFeature,
                scorecardsFeature,
                hiringDecisionsFeature,
                offerManagementFeature,
                messagingFeature,
                analyticsFeature
        );

        catalogDtoMap = new HashMap<>();
        for (FeatureCatalogEntryEntity entity : allRecruitmentFeatures) {
            FeatureCatalogDto dto = FeatureCatalogDto.builder()
                    .featureKey(entity.getFeatureKey())
                    .displayName(entity.getDisplayName())
                    .category(entity.getCategory())
                    .classification(entity.getClassification())
                    .entitlementType(entity.getEntitlementType())
                    .audience(entity.getAudience())
                    .isMandatory(entity.getIsMandatory())
                    .dependencies(parseJsonList(entity.getDependenciesJson()))
                    .incompatibilities(parseJsonList(entity.getIncompatibilitiesJson()))
                    .build();
            catalogDtoMap.put(entity.getFeatureKey(), dto);
        }
    }

    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank() || "[]".equals(json)) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    // =========================================================================
    // SECTION 1: FEATURE CATALOG DEFINITION & METADATA TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Feature Catalog Definitions & Validation")
    class FeatureCatalogTests {

        @Test
        @DisplayName("Should register valid recruitment feature in catalog successfully")
        void testRegisterValidFeature() {
            when(catalogRepository.findByFeatureKey(anyString())).thenReturn(Optional.empty());
            when(catalogRepository.save(any(FeatureCatalogEntryEntity.class))).thenAnswer(i -> {
                FeatureCatalogEntryEntity entity = i.getArgument(0);
                entity.setId(101L);
                return entity;
            });

            FeatureRegistrationRequest req = FeatureRegistrationRequest.builder()
                    .featureKey("APPLICATION_PIPELINE")
                    .displayName("Candidate Application Pipeline")
                    .description("Core recruitment pipeline")
                    .category(FeatureCategory.APPLICATION_MANAGEMENT)
                    .classification(FeatureClassification.CORE)
                    .entitlementType(EntitlementType.BOOLEAN)
                    .audience(FeatureAudience.COMPANY)
                    .isMandatory(true)
                    .supportedPlansJson("[\"FREE\",\"PRO\"]")
                    .dependenciesJson("[]")
                    .incompatibilitiesJson("[]")
                    .build();

            FeatureCatalogDto created = catalogService.registerOrUpdateFeature(req);

            assertThat(created).isNotNull();
            assertThat(created.getFeatureKey()).isEqualTo("application_pipeline");
            assertThat(created.getCategory()).isEqualTo(FeatureCategory.APPLICATION_MANAGEMENT);
            assertThat(created.getIsMandatory()).isTrue();
            verify(catalogRepository).save(any(FeatureCatalogEntryEntity.class));
        }

        @Test
        @DisplayName("Should prevent self-dependency during feature registration")
        void testPreventSelfDependency() {
            when(catalogRepository.findByFeatureKey(anyString())).thenReturn(Optional.empty());

            FeatureRegistrationRequest req = FeatureRegistrationRequest.builder()
                    .featureKey("APPLICATION_PIPELINE")
                    .displayName("Self Dependency Test")
                    .category(FeatureCategory.APPLICATION_MANAGEMENT)
                    .classification(FeatureClassification.CORE)
                    .entitlementType(EntitlementType.BOOLEAN)
                    .audience(FeatureAudience.COMPANY)
                    .dependenciesJson("[\"application_pipeline\"]")
                    .build();

            assertThatThrownBy(() -> catalogService.registerOrUpdateFeature(req))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("cannot depend on itself");
        }

        @Test
        @DisplayName("Should prevent disabling mandatory platform capabilities")
        void testGuardMandatoryPlatformCapability() {
            when(catalogRepository.findByFeatureKey(anyString())).thenReturn(Optional.of(appPipelineFeature));

            assertThatThrownBy(() -> catalogService.updateFeatureStatus("APPLICATION_PIPELINE", FeatureStatus.DISABLED))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot disable mandatory platform capability");
        }
    }

    // =========================================================================
    // SECTION 2: DETERMINISTIC DEPENDENCY & INCOMPATIBILITY ENGINE TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Deterministic Dependency & Incompatibility Engine")
    class DependencyEngineTests {

        @Test
        @DisplayName("Should pass validation when all cascading dependencies are met")
        void testValidCascadingDependencies() {
            Map<String, Boolean> enabledMap = Map.of(
                    "APPLICATION_PIPELINE", true,
                    "INTERVIEW_SCHEDULING", true,
                    "INTERVIEW_EVALUATION_SCORECARDS", true
            );

            DependencyValidationResult result = dependencyEngine.validatePlanFeatureSelection(
                    enabledMap,
                    Map.of(),
                    catalogDtoMap
            );

            assertThat(result.isValid()).isTrue();
            assertThat(result.getErrors()).isEmpty();
            assertThat(result.getMissingDependencies()).isEmpty();
        }

        @Test
        @DisplayName("Should fail validation when a prerequisite dependency is missing")
        void testMissingDependencyDetected() {
            // Selected: INTERVIEW_EVALUATION_SCORECARDS without INTERVIEW_SCHEDULING
            Map<String, Boolean> enabledMap = Map.of(
                    "APPLICATION_PIPELINE", true,
                    "INTERVIEW_EVALUATION_SCORECARDS", true
            );

            DependencyValidationResult result = dependencyEngine.validatePlanFeatureSelection(
                    enabledMap,
                    Map.of(),
                    catalogDtoMap
            );

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).isNotEmpty();
            assertThat(result.getMissingDependencies()).contains("INTERVIEW_SCHEDULING");
        }

        @Test
        @DisplayName("Should detect circular dependency chains and reject graph")
        void testCircularDependencyDetection() {
            // Setup cyclic features: A -> B -> C -> A
            FeatureCatalogEntryEntity featA = FeatureCatalogEntryEntity.builder()
                    .featureKey("FEAT_A").dependenciesJson("[\"FEAT_B\"]").incompatibilitiesJson("[]").build();
            FeatureCatalogEntryEntity featB = FeatureCatalogEntryEntity.builder()
                    .featureKey("FEAT_B").dependenciesJson("[\"FEAT_C\"]").incompatibilitiesJson("[]").build();
            FeatureCatalogEntryEntity featC = FeatureCatalogEntryEntity.builder()
                    .featureKey("FEAT_C").dependenciesJson("[\"FEAT_A\"]").incompatibilitiesJson("[]").build();

            List<FeatureCatalogEntryEntity> cyclicFeatures = List.of(featA, featB, featC);

            DependencyValidationResult result = dependencyEngine.validateFeatureGraph(cyclicFeatures);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getCircularDependencyChains()).isNotEmpty();
            assertThat(result.getErrors()).anyMatch(err -> err.contains("Circular dependency detected"));
        }

        @Test
        @DisplayName("Should detect and reject incompatible features enabled together")
        void testIncompatibleFeaturesRejected() {
            FeatureCatalogDto featLegacy = FeatureCatalogDto.builder()
                    .featureKey("LEGACY_MESSAGING")
                    .displayName("Legacy Messaging")
                    .dependencies(List.of())
                    .incompatibilities(List.of("CANDIDATE_RECRUITER_MESSAGING"))
                    .build();

            Map<String, FeatureCatalogDto> updatedCatalog = new HashMap<>(catalogDtoMap);
            updatedCatalog.put("LEGACY_MESSAGING", featLegacy);

            Map<String, Boolean> enabledMap = Map.of(
                    "APPLICATION_PIPELINE", true,
                    "CANDIDATE_RECRUITER_MESSAGING", true,
                    "LEGACY_MESSAGING", true
            );

            DependencyValidationResult result = dependencyEngine.validatePlanFeatureSelection(
                    enabledMap,
                    Map.of(),
                    updatedCatalog
            );

            assertThat(result.isValid()).isFalse();
            assertThat(result.getIncompatibleFeatures()).isNotEmpty();
            assertThat(result.getErrors()).anyMatch(err -> err.contains("is incompatible with enabled feature"));
        }

        @Test
        @DisplayName("Should accurately resolve cascading dependencies (upstream requirements)")
        void testResolveCascadingDependencies() {
            // OFFER_MANAGEMENT requires HIRING_DECISION_WORKFLOW -> INTERVIEW_EVALUATION_SCORECARDS -> INTERVIEW_SCHEDULING -> APPLICATION_PIPELINE
            Set<String> upstream = dependencyEngine.resolveCascadingDependencies("OFFER_MANAGEMENT", catalogDtoMap);

            assertThat(upstream).containsExactlyInAnyOrder(
                    "HIRING_DECISION_WORKFLOW",
                    "INTERVIEW_EVALUATION_SCORECARDS",
                    "INTERVIEW_SCHEDULING",
                    "APPLICATION_PIPELINE"
            );
        }

        @Test
        @DisplayName("Should accurately resolve dependent features (downstream impact on deselect)")
        void testResolveDependentFeatures() {
            List<String> allActive = List.of(
                    "APPLICATION_PIPELINE",
                    "ADVANCED_SCREENING",
                    "INTERVIEW_SCHEDULING",
                    "INTERVIEW_EVALUATION_SCORECARDS",
                    "HIRING_DECISION_WORKFLOW",
                    "OFFER_MANAGEMENT",
                    "CANDIDATE_RECRUITER_MESSAGING",
                    "RECRUITMENT_ANALYTICS"
            );

            // If APPLICATION_PIPELINE is disabled, all downstream features are affected
            Set<String> downstream = dependencyEngine.resolveDependents("APPLICATION_PIPELINE", allActive, catalogDtoMap);

            assertThat(downstream).contains(
                    "ADVANCED_SCREENING",
                    "INTERVIEW_SCHEDULING",
                    "INTERVIEW_EVALUATION_SCORECARDS",
                    "HIRING_DECISION_WORKFLOW",
                    "OFFER_MANAGEMENT",
                    "CANDIDATE_RECRUITER_MESSAGING",
                    "RECRUITMENT_ANALYTICS"
            );
        }
    }

    // =========================================================================
    // SECTION 3: PLAN BUILDER & AUDIT TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Dynamic Checkbox Plan Builder & Configuration")
    class PlanBuilderTests {

        private SubscriptionPlanEntity samplePlan;

        @BeforeEach
        void initPlan() {
            samplePlan = SubscriptionPlanEntity.builder()
                    .id(10L)
                    .code("ENTERPRISE_CUSTOM")
                    .name("Enterprise Custom Plan")
                    .price(new BigDecimal("199.00"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .status(PlanStatus.ACTIVE)
                    .audience(PlanAudience.COMPANY)
                    .version(1L)
                    .build();
        }

        @Test
        @DisplayName("Reviewing configuration with broken dependencies returns validation errors")
        void testReviewConfigurationReturnsDependencyErrors() {
            when(planRepository.findById(10L)).thenReturn(Optional.of(samplePlan));
            when(catalogRepository.searchFeatures(any(), any(), any(), any(), any())).thenReturn(List.of(
                    appPipelineFeature,
                    interviewSchedulingFeature,
                    scorecardsFeature
            ));

            // Existing configuration in capability repository
            PlanCapabilityEntity c1 = PlanCapabilityEntity.builder()
                    .planId(10L).featureCode("APPLICATION_PIPELINE").status(PlanCapabilityStatus.ACTIVE).booleanValue(true).build();
            PlanCapabilityEntity c2 = PlanCapabilityEntity.builder()
                    .planId(10L).featureCode("INTERVIEW_SCHEDULING").status(PlanCapabilityStatus.ACTIVE).booleanValue(true).build();
            PlanCapabilityEntity c3 = PlanCapabilityEntity.builder()
                    .planId(10L).featureCode("INTERVIEW_EVALUATION_SCORECARDS").status(PlanCapabilityStatus.ACTIVE).booleanValue(true).build();
            when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(10L)).thenReturn(List.of(c1, c2, c3));

            // Request selects SCORECARDS enabled, but disables INTERVIEW_SCHEDULING
            SavePlanConfigurationRequest request = SavePlanConfigurationRequest.builder()
                    .features(List.of(
                            PlanFeatureConfigurationItemDto.builder()
                                    .featureKey("APPLICATION_PIPELINE")
                                    .enabled(true)
                                    .build(),
                            PlanFeatureConfigurationItemDto.builder()
                                    .featureKey("INTERVIEW_SCHEDULING")
                                    .enabled(false)
                                    .build(),
                            PlanFeatureConfigurationItemDto.builder()
                                    .featureKey("INTERVIEW_EVALUATION_SCORECARDS")
                                    .enabled(true)
                                    .build()
                    ))
                    .build();

            PlanConfigurationReviewDto reviewed = planBuilderService.reviewConfigurationChanges(10L, request);

            assertThat(reviewed.getValidationErrors()).isNotEmpty();
            assertThat(reviewed.getValidationErrors()).anyMatch(err -> err.contains("INTERVIEW_SCHEDULING"));
        }
    }

    // =========================================================================
    // SECTION 4: ENTITLEMENT EVALUATION CONTRACT TESTS
    // =========================================================================
    @Nested
    @DisplayName("4. Recruitment Entitlement Evaluation Engine")
    class EntitlementEvaluationTests {

        private SubscriptionPlanEntity proPlan;
        private SubscriptionEntity activeSubscription;

        @BeforeEach
        void initEntitlements() {
            proPlan = SubscriptionPlanEntity.builder()
                    .id(20L)
                    .code("PRO")
                    .name("Pro Recruitment Plan")
                    .price(new BigDecimal("99.00"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .status(PlanStatus.ACTIVE)
                    .audience(PlanAudience.COMPANY)
                    .version(2L)
                    .build();

            activeSubscription = SubscriptionEntity.builder()
                    .id(301L)
                    .companyId(500L)
                    .planId(20L)
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPeriodEnd(LocalDateTime.now().plusMonths(6))
                    .build();
        }

        @Test
        @DisplayName("Active subscription returns all entitled recruitment features with correct limits")
        void testEvaluateActiveSubscription() {
            when(subscriptionRepository.findByCompanyId(500L)).thenReturn(List.of(activeSubscription));
            when(planRepository.findById(20L)).thenReturn(Optional.of(proPlan));
            when(planRepository.findByCode(anyString())).thenReturn(Optional.of(proPlan));

            // Plan capabilities for PRO plan: Pipeline, Scheduling (Limit 50), Scorecards, Messaging
            PlanCapabilityEntity c1 = PlanCapabilityEntity.builder()
                    .planId(20L).featureCode("APPLICATION_PIPELINE").status(PlanCapabilityStatus.ACTIVE)
                    .isIncluded(true).booleanValue(true).build();
            PlanCapabilityEntity c2 = PlanCapabilityEntity.builder()
                    .planId(20L).featureCode("INTERVIEW_SCHEDULING").status(PlanCapabilityStatus.ACTIVE)
                    .isIncluded(true).booleanValue(true).numericLimit(50L).isUnlimited(false).build();
            PlanCapabilityEntity c3 = PlanCapabilityEntity.builder()
                    .planId(20L).featureCode("INTERVIEW_EVALUATION_SCORECARDS").status(PlanCapabilityStatus.ACTIVE)
                    .isIncluded(true).booleanValue(true).build();
            PlanCapabilityEntity c4 = PlanCapabilityEntity.builder()
                    .planId(20L).featureCode("CANDIDATE_RECRUITER_MESSAGING").status(PlanCapabilityStatus.ACTIVE)
                    .isIncluded(true).booleanValue(true).build();

            when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(20L)).thenReturn(List.of(c1, c2, c3, c4));

            RecruitmentEntitlementEvaluationContractDto evaluation = entitlementEvaluationService.evaluateCompanyEntitlements(500L);

            assertThat(evaluation).isNotNull();
            assertThat(evaluation.getCompanyId()).isEqualTo(500L);
            assertThat(evaluation.getPlanId()).isEqualTo("PRO");
            assertThat(evaluation.getSubscriptionStatus()).isEqualTo("ACTIVE");
            assertThat(evaluation.isEntitled()).isTrue();

            // Pipeline is entitled
            FeatureEntitlementDetailDto pipeline = evaluation.getEntitlements().get("APPLICATION_PIPELINE");
            assertThat(pipeline.isEnabled()).isTrue();

            // Interview scheduling is entitled with limit 50
            FeatureEntitlementDetailDto scheduling = evaluation.getEntitlements().get("INTERVIEW_SCHEDULING");
            assertThat(scheduling.isEnabled()).isTrue();
            assertThat(scheduling.getNumericLimit()).isEqualTo(50L);
            assertThat(scheduling.getIsUnlimited()).isFalse();

            // Offer management was NOT assigned to PRO -> should be disabled
            FeatureEntitlementDetailDto offers = evaluation.getEntitlements().get("OFFER_MANAGEMENT");
            assertThat(offers.isEnabled()).isFalse();
        }

        @Test
        @DisplayName("Missing or expired subscription falls back to FREE tier defaults")
        void testFallbackToFreeTierWhenNoActiveSubscription() {
            when(subscriptionRepository.findByCompanyId(999L)).thenReturn(List.of()); // No subscriptions

            RecruitmentEntitlementEvaluationContractDto evaluation = entitlementEvaluationService.evaluateCompanyEntitlements(999L);

            assertThat(evaluation).isNotNull();
            assertThat(evaluation.getCompanyId()).isEqualTo(999L);
            assertThat(evaluation.getPlanId()).isEqualTo("FREE");
            assertThat(evaluation.getSubscriptionStatus()).isEqualTo("NONE");
            assertThat(evaluation.isEntitled()).isFalse();

            // Mandatory platform feature APPLICATION_PIPELINE is enabled
            assertThat(evaluation.getEntitlements().get("APPLICATION_PIPELINE").isEnabled()).isTrue();

            // Non-free feature ADVANCED_SCREENING is disabled
            assertThat(evaluation.getEntitlements().get("ADVANCED_SCREENING").isEnabled()).isFalse();
        }

        @Test
        @DisplayName("Disabling prerequisite dependency disables dependent at runtime")
        void testEnforceDependencyRuleAtEvaluationTime() {
            when(subscriptionRepository.findByCompanyId(500L)).thenReturn(List.of(activeSubscription));
            when(planRepository.findById(20L)).thenReturn(Optional.of(proPlan));
            when(planRepository.findByCode(anyString())).thenReturn(Optional.of(proPlan));

            // Plan improperly enabled SCORECARDS but disabled INTERVIEW_SCHEDULING
            PlanCapabilityEntity c1 = PlanCapabilityEntity.builder()
                    .planId(20L).featureCode("APPLICATION_PIPELINE").status(PlanCapabilityStatus.ACTIVE)
                    .isIncluded(true).booleanValue(true).build();
            PlanCapabilityEntity c2 = PlanCapabilityEntity.builder()
                    .planId(20L).featureCode("INTERVIEW_SCHEDULING").status(PlanCapabilityStatus.ACTIVE)
                    .isIncluded(true).booleanValue(false).build();
            PlanCapabilityEntity c3 = PlanCapabilityEntity.builder()
                    .planId(20L).featureCode("INTERVIEW_EVALUATION_SCORECARDS").status(PlanCapabilityStatus.ACTIVE)
                    .isIncluded(true).booleanValue(true).build();

            when(capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(20L)).thenReturn(List.of(c1, c2, c3));

            RecruitmentEntitlementEvaluationContractDto evaluation = entitlementEvaluationService.evaluateCompanyEntitlements(500L);

            // SCORECARDS depends on INTERVIEW_SCHEDULING, which is disabled (false) -> SCORECARDS must be forced to false!
            FeatureEntitlementDetailDto scorecards = evaluation.getEntitlements().get("INTERVIEW_EVALUATION_SCORECARDS");
            assertThat(scorecards.isEnabled()).isFalse();
        }
    }
}
