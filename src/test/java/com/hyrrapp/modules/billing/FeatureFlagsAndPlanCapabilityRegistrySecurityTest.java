package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.billing.capability.*;
import com.hyrrapp.modules.billing.capability.dto.*;
import com.hyrrapp.modules.billing.domain.exception.FeatureAccessDeniedException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionImmutableException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.EntitlementDecisionDto;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.PlanVersionEntity;
import com.hyrrapp.modules.billing.entity.PlanVersionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.featureflag.dto.EvaluationReasonCode;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationResult;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 27: Feature Flags & Plan Capability Registry Security & Architecture Tests")
public class FeatureFlagsAndPlanCapabilityRegistrySecurityTest {

    @Mock
    private PlanCapabilityRepository planCapabilityRepository;

    @Mock
    private FeatureDependencyRepository featureDependencyRepository;

    @Mock
    private BillingFeatureAuditEventRepository auditEventRepository;

    @Mock
    private PlanVersionRepository planVersionRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private FeatureEvaluationEngine featureEvaluationEngine;

    @Mock
    private EntitlementEvaluationService entitlementEvaluationService;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private Authentication auth;

    private PlanCapabilityServiceImpl planCapabilityService;
    private UnifiedFeatureAccessServiceImpl unifiedFeatureAccessService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        planCapabilityService = new PlanCapabilityServiceImpl(
                planCapabilityRepository,
                featureDependencyRepository,
                auditEventRepository,
                planVersionRepository,
                subscriptionPlanRepository,
                featureFlagRepository,
                objectMapper
        );

        unifiedFeatureAccessService = new UnifiedFeatureAccessServiceImpl(
                featureEvaluationEngine,
                entitlementEvaluationService,
                featureDependencyRepository,
                billingAccountRepository,
                billingOwnershipGuard
        );

        when(auth.isAuthenticated()).thenReturn(true);
        when(auth.getName()).thenReturn("test-user@hyrrapp.com");
    }

    @Nested
    @DisplayName("Plan Capability Lifecycle & Version Immutability Tests")
    class PlanCapabilityLifecycleTests {

        @Test
        @DisplayName("Draft plan version allows upserting new capabilities")
        void testUpsertPlanCapabilitySuccessOnDraftVersion() {
            PlanVersionEntity draftVersion = PlanVersionEntity.builder()
                    .id(101L)
                    .planId(10L)
                    .versionNumber(2)
                    .status(PlanVersionStatus.DRAFT)
                    .build();
            when(planVersionRepository.findById(101L)).thenReturn(Optional.of(draftVersion));
            when(planCapabilityRepository.findByPlanVersionIdAndFeatureCode(101L, "ADVANCED_ANALYTICS"))
                    .thenReturn(Optional.empty());

            when(planCapabilityRepository.save(any(PlanCapabilityEntity.class))).thenAnswer(invocation -> {
                PlanCapabilityEntity entity = invocation.getArgument(0);
                entity.setId(501L);
                return entity;
            });

            UpsertPlanCapabilityRequest request = UpsertPlanCapabilityRequest.builder()
                    .featureCode("ADVANCED_ANALYTICS")
                    .featureName("Advanced Reporting & Analytics")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .isIncluded(true)
                    .build();

            PlanCapabilityDto dto = planCapabilityService.upsertPlanCapability(101L, request, "admin@hyrrapp.com");

            assertNotNull(dto);
            assertEquals("ADVANCED_ANALYTICS", dto.getFeatureCode());
            assertTrue(dto.getIsIncluded());
            verify(planCapabilityRepository).save(any(PlanCapabilityEntity.class));
            verify(auditEventRepository).save(any(BillingFeatureAuditEventEntity.class));
        }

        @Test
        @DisplayName("Published plan version rejects capability modifications to protect historical subscriptions")
        void testUpsertPlanCapabilityFailsOnPublishedVersion() {
            PlanVersionEntity publishedVersion = PlanVersionEntity.builder()
                    .id(202L)
                    .planId(10L)
                    .versionNumber(1)
                    .status(PlanVersionStatus.PUBLISHED)
                    .build();
            when(planVersionRepository.findById(202L)).thenReturn(Optional.of(publishedVersion));

            UpsertPlanCapabilityRequest request = UpsertPlanCapabilityRequest.builder()
                    .featureCode("AI_MATCHING")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .build();

            assertThrows(PlanVersionImmutableException.class, () ->
                    planCapabilityService.upsertPlanCapability(202L, request, "admin@hyrrapp.com")
            );

            verify(planCapabilityRepository, never()).save(any());
        }

        @Test
        @DisplayName("Published plan version rejects capability deletion")
        void testDeletePlanCapabilityFailsOnPublishedVersion() {
            PlanVersionEntity publishedVersion = PlanVersionEntity.builder()
                    .id(202L)
                    .status(PlanVersionStatus.PUBLISHED)
                    .build();
            when(planVersionRepository.findById(202L)).thenReturn(Optional.of(publishedVersion));

            assertThrows(PlanVersionImmutableException.class, () ->
                    planCapabilityService.deletePlanCapability(202L, "AI_MATCHING", "admin@hyrrapp.com")
            );

            verify(planCapabilityRepository, never()).delete(any());
        }

        @Test
        @DisplayName("Cloning plan capabilities copies all features to new draft version")
        void testCloneCapabilitiesSuccess() {
            PlanCapabilityEntity sourceCap = PlanCapabilityEntity.builder()
                    .id(1L)
                    .planId(5L)
                    .planVersionId(100L)
                    .featureCode("RESUME_PARSING")
                    .featureName("Resume Parser")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .isIncluded(true)
                    .build();

            PlanVersionEntity targetDraft = PlanVersionEntity.builder()
                    .id(101L)
                    .planId(5L)
                    .status(PlanVersionStatus.DRAFT)
                    .build();

            when(planCapabilityRepository.findByPlanVersionId(100L)).thenReturn(List.of(sourceCap));
            when(planVersionRepository.findById(101L)).thenReturn(Optional.of(targetDraft));
            when(planCapabilityRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

            List<PlanCapabilityDto> cloned = planCapabilityService.cloneCapabilities(100L, 101L, "admin@hyrrapp.com");

            assertEquals(1, cloned.size());
            assertEquals("RESUME_PARSING", cloned.get(0).getFeatureCode());
            assertEquals(101L, cloned.get(0).getPlanVersionId());
            assertEquals(PlanCapabilityStatus.DRAFT, cloned.get(0).getStatus());
        }
    }

    @Nested
    @DisplayName("Feature Dependencies & Cycle Detection Tests")
    class FeatureDependencyTests {

        @Test
        @DisplayName("Feature cannot depend on itself")
        void testAddDependencyRejectsSelfDependency() {
            CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                    .featureCode("ADVANCED_ANALYTICS")
                    .dependsOnFeatureCode("ADVANCED_ANALYTICS")
                    .dependencyType(FeatureDependencyType.REQUIRED)
                    .build();

            assertThrows(BadRequestException.class, () ->
                    planCapabilityService.addDependency(request, "admin@hyrrapp.com")
            );
        }

        @Test
        @DisplayName("Circular dependencies (A -> B -> A) are prevented via graph cycle detection")
        void testAddDependencyRejectsCircularDependency() {
            // Existing dependency: B depends on A
            FeatureDependencyEntity bDependsOnA = FeatureDependencyEntity.builder()
                    .featureCode("FEATURE_B")
                    .dependsOnFeatureCode("FEATURE_A")
                    .isActive(true)
                    .build();

            when(featureDependencyRepository.findByFeatureCodeAndIsActiveTrue("FEATURE_B"))
                    .thenReturn(List.of(bDependsOnA));

            // Now attempt to add: A depends on B
            CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                    .featureCode("FEATURE_A")
                    .dependsOnFeatureCode("FEATURE_B")
                    .dependencyType(FeatureDependencyType.REQUIRED)
                    .build();

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    planCapabilityService.addDependency(request, "admin@hyrrapp.com")
            );
            assertTrue(ex.getMessage().contains("Cyclic dependency detected"));
            verify(featureDependencyRepository, never()).save(any());
        }

        @Test
        @DisplayName("Valid non-cyclic dependency is saved and audited")
        void testAddValidDependencySuccess() {
            when(featureDependencyRepository.findByFeatureCodeAndIsActiveTrue("FEATURE_B"))
                    .thenReturn(Collections.emptyList());
            when(featureDependencyRepository.findByFeatureCodeAndDependsOnFeatureCode("FEATURE_A", "FEATURE_B"))
                    .thenReturn(Optional.empty());

            when(featureDependencyRepository.save(any(FeatureDependencyEntity.class))).thenAnswer(inv -> {
                FeatureDependencyEntity e = inv.getArgument(0);
                e.setId(88L);
                return e;
            });

            CreateFeatureDependencyRequest request = CreateFeatureDependencyRequest.builder()
                    .featureCode("FEATURE_A")
                    .dependsOnFeatureCode("FEATURE_B")
                    .dependencyType(FeatureDependencyType.REQUIRED)
                    .build();

            FeatureDependencyDto dto = planCapabilityService.addDependency(request, "admin@hyrrapp.com");

            assertNotNull(dto);
            assertEquals("FEATURE_A", dto.getFeatureCode());
            assertEquals("FEATURE_B", dto.getDependsOnFeatureCode());
            verify(auditEventRepository).save(any());
        }
    }

    @Nested
    @DisplayName("Emergency Kill-Switch Tests")
    class EmergencyKillSwitchTests {

        @Test
        @DisplayName("Emergency disable immediately disables operational flag and creates audit event")
        void testEmergencyDisableFeature() {
            FeatureFlag flag = FeatureFlag.builder()
                    .id(1L)
                    .flagKey("CRITICAL_FEATURE")
                    .enabled(true)
                    .status(FeatureFlagStatus.ACTIVE)
                    .build();

            when(featureFlagRepository.findByFlagKey("CRITICAL_FEATURE")).thenReturn(Optional.of(flag));

            EmergencyDisableFeatureRequest req = EmergencyDisableFeatureRequest.builder()
                    .featureKey("CRITICAL_FEATURE")
                    .reason("High security vulnerability discovered in upstream service")
                    .build();

            planCapabilityService.emergencyDisableFeature(req, "ciso@hyrrapp.com");

            assertFalse(flag.isEnabled());
            assertEquals(FeatureFlagStatus.DISABLED, flag.getStatus());
            verify(featureFlagRepository).save(flag);
            verify(auditEventRepository).save(any(BillingFeatureAuditEventEntity.class));
        }
    }

    @Nested
    @DisplayName("5-Dimensional Unified Feature Access Engine Scenarios")
    class UnifiedAccessEngineScenarios {

        @Test
        @DisplayName("Scenario A — Globally enabled feature: Flag ON + Plan INCLUDED + Sub ACTIVE + User AUTH -> ALLOWED")
        void testScenarioA_GloballyEnabledFeatureAllowed() {
            String featureKey = "ADVANCED_ANALYTICS";
            Long companyId = 10L;
            Long billingAccountId = 1L;

            // 1. User authorized
            // (no exception from billingOwnershipGuard.assertCompanyAccess)

            // 2. Operational flag enabled
            FeatureEvaluationResult flagResult = FeatureEvaluationResult.builder()
                    .featureKey(featureKey)
                    .enabled(true)
                    .reasonCode(EvaluationReasonCode.FEATURE_ENABLED)
                    .reason("Operational flag is globally active")
                    .build();
            when(featureEvaluationEngine.evaluate(eq(featureKey), any())).thenReturn(flagResult);

            // 3. No unmet dependencies
            when(featureDependencyRepository.findByFeatureCodeAndIsActiveTrue(featureKey))
                    .thenReturn(Collections.emptyList());

            // 4. Module 26 Entitlement allowed
            EntitlementDecisionDto entDecision = EntitlementDecisionDto.allowed(
                    featureKey,
                    "Advanced Analytics",
                    "ENTITLED",
                    "Feature included in Pro plan",
                    EntitlementValueType.BOOLEAN,
                    true,
                    -1L,
                    0L,
                    billingAccountId,
                    100L,
                    null,
                    5L,
                    "PLAN"
            );
            when(entitlementEvaluationService.evaluateForTenant(eq(billingAccountId), eq(companyId), eq(featureKey), eq(0L), eq(auth)))
                    .thenReturn(entDecision);

            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    featureKey, 2L, companyId, billingAccountId, 0L, auth
            );

            assertTrue(decision.isAllowed());
            assertEquals("ALLOWED", decision.getDecision());
            assertEquals("NONE", decision.getDenialCategory());
            assertTrue(decision.isOperationalFlagEnabled());
            assertTrue(decision.isPlanCapabilityIncluded());
            assertTrue(decision.isSubscriptionEntitled());
            assertTrue(decision.isUserAuthorized());
        }

        @Test
        @DisplayName("Scenario B — Operational shutdown: Plan includes feature, but flag disabled -> DENIED with OPERATIONAL_FLAG")
        void testScenarioB_OperationalShutdownDeniesAccess() {
            String featureKey = "AI_MATCHING";
            Long companyId = 10L;
            Long billingAccountId = 1L;

            // Operational flag is disabled (e.g. kill-switch active or maintenance)
            FeatureEvaluationResult flagResult = FeatureEvaluationResult.builder()
                    .featureKey(featureKey)
                    .enabled(false)
                    .reasonCode(EvaluationReasonCode.FEATURE_DISABLED)
                    .reason("Kill-switch active: feature taken offline for maintenance")
                    .build();
            when(featureEvaluationEngine.evaluate(eq(featureKey), any())).thenReturn(flagResult);

            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    featureKey, 2L, companyId, billingAccountId, 0L, auth
            );

            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("OPERATIONAL_FLAG", decision.getDenialCategory());
            assertEquals("FEATURE_DISABLED", decision.getReasonCode());
            assertFalse(decision.isOperationalFlagEnabled());
            // Fail-closed: Module 26 entitlement check never bypassed
        }

        @Test
        @DisplayName("Scenario C — Plan restriction: Flag ON, but plan excludes feature -> DENIED with PLAN_CAPABILITY")
        void testScenarioC_PlanRestrictionDeniesAccess() {
            String featureKey = "CUSTOM_BRANDING";
            Long companyId = 10L;
            Long billingAccountId = 1L;

            // Flag is ON
            FeatureEvaluationResult flagResult = FeatureEvaluationResult.builder()
                    .featureKey(featureKey)
                    .enabled(true)
                    .reasonCode(EvaluationReasonCode.FEATURE_ENABLED)
                    .build();
            when(featureEvaluationEngine.evaluate(eq(featureKey), any())).thenReturn(flagResult);
            when(featureDependencyRepository.findByFeatureCodeAndIsActiveTrue(featureKey))
                    .thenReturn(Collections.emptyList());

            // Plan excludes feature
            EntitlementDecisionDto entDecision = EntitlementDecisionDto.denied(
                    featureKey,
                    "Custom Career Page",
                    "FEATURE_NOT_INCLUDED",
                    "Feature is not included in current Starter plan",
                    EntitlementValueType.BOOLEAN,
                    0L,
                    0L,
                    billingAccountId,
                    100L,
                    null,
                    5L,
                    "PLAN"
            );
            when(entitlementEvaluationService.evaluateForTenant(eq(billingAccountId), eq(companyId), eq(featureKey), eq(0L), eq(auth)))
                    .thenReturn(entDecision);

            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    featureKey, 2L, companyId, billingAccountId, 0L, auth
            );

            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("PLAN_CAPABILITY", decision.getDenialCategory());
            assertEquals("FEATURE_NOT_INCLUDED", decision.getReasonCode());
            assertTrue(decision.isOperationalFlagEnabled());
            assertFalse(decision.isPlanCapabilityIncluded());
        }

        @Test
        @DisplayName("Scenario D — Subscription expired: Flag ON + Plan has feature, but sub EXPIRED -> DENIED with SUBSCRIPTION_ENTITLEMENT")
        void testScenarioD_SubscriptionExpiredDeniesAccess() {
            String featureKey = "RESUME_PARSING";
            Long companyId = 10L;
            Long billingAccountId = 1L;

            FeatureEvaluationResult flagResult = FeatureEvaluationResult.builder()
                    .featureKey(featureKey)
                    .enabled(true)
                    .reasonCode(EvaluationReasonCode.FEATURE_ENABLED)
                    .build();
            when(featureEvaluationEngine.evaluate(eq(featureKey), any())).thenReturn(flagResult);
            when(featureDependencyRepository.findByFeatureCodeAndIsActiveTrue(featureKey))
                    .thenReturn(Collections.emptyList());

            EntitlementDecisionDto entDecision = EntitlementDecisionDto.denied(
                    featureKey,
                    "Resume Parser",
                    "SUBSCRIPTION_EXPIRED",
                    "Subscription expired on 2026-09-30. Renewal required.",
                    EntitlementValueType.BOOLEAN,
                    0L,
                    0L,
                    billingAccountId,
                    100L,
                    null,
                    5L,
                    "PLAN"
            );
            when(entitlementEvaluationService.evaluateForTenant(eq(billingAccountId), eq(companyId), eq(featureKey), eq(0L), eq(auth)))
                    .thenReturn(entDecision);

            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    featureKey, 2L, companyId, billingAccountId, 0L, auth
            );

            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("SUBSCRIPTION_ENTITLEMENT", decision.getDenialCategory());
            assertEquals("SUBSCRIPTION_EXPIRED", decision.getReasonCode());
        }

        @Test
        @DisplayName("Scenario E — Dependency evaluation: Prerequisite flag disabled -> DENIED with DEPENDENCY_UNMET")
        void testScenarioE_DependencyEvaluationFailsWhenPrerequisiteFlagDisabled() {
            String featureKey = "ADVANCED_ANALYTICS";
            Long companyId = 10L;
            Long billingAccountId = 1L;

            // Target feature flag is ON
            when(featureEvaluationEngine.evaluate(eq(featureKey), any()))
                    .thenReturn(FeatureEvaluationResult.builder().featureKey(featureKey).enabled(true).build());

            // Target depends on JOB_POSTINGS
            FeatureDependencyEntity dep = FeatureDependencyEntity.builder()
                    .featureCode(featureKey)
                    .dependsOnFeatureCode("JOB_POSTINGS")
                    .isActive(true)
                    .build();
            when(featureDependencyRepository.findByFeatureCodeAndIsActiveTrue(featureKey))
                    .thenReturn(List.of(dep));

            // Prerequisite flag is OFF
            when(featureEvaluationEngine.isEnabled(eq("JOB_POSTINGS"), any())).thenReturn(false);

            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    featureKey, 2L, companyId, billingAccountId, 0L, auth
            );

            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("DEPENDENCY_UNMET", decision.getDenialCategory());
            assertEquals("PREREQUISITE_FLAG_DISABLED", decision.getReasonCode());
            assertTrue(decision.getMessage().contains("JOB_POSTINGS"));
        }

        @Test
        @DisplayName("Scenario E — Dependency evaluation: Prerequisite plan excluded -> DENIED with DEPENDENCY_UNMET")
        void testScenarioE_DependencyEvaluationFailsWhenPrerequisitePlanExcluded() {
            String featureKey = "AI_MATCHING";
            Long companyId = 10L;
            Long billingAccountId = 1L;

            when(featureEvaluationEngine.evaluate(eq(featureKey), any()))
                    .thenReturn(FeatureEvaluationResult.builder().featureKey(featureKey).enabled(true).build());

            FeatureDependencyEntity dep = FeatureDependencyEntity.builder()
                    .featureCode(featureKey)
                    .dependsOnFeatureCode("CANDIDATE_SEARCH")
                    .isActive(true)
                    .build();
            when(featureDependencyRepository.findByFeatureCodeAndIsActiveTrue(featureKey))
                    .thenReturn(List.of(dep));

            // Prerequisite flag is ON
            when(featureEvaluationEngine.isEnabled(eq("CANDIDATE_SEARCH"), any())).thenReturn(true);
            // But prerequisite plan entitlement is missing
            when(entitlementEvaluationService.hasCapability(billingAccountId, "CANDIDATE_SEARCH"))
                    .thenReturn(false);

            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    featureKey, 2L, companyId, billingAccountId, 0L, auth
            );

            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("DEPENDENCY_UNMET", decision.getDenialCategory());
            assertEquals("PREREQUISITE_PLAN_EXCLUDED", decision.getReasonCode());
        }

        @Test
        @DisplayName("Scenario F — Tenant isolation: Cross-tenant access attempt is caught -> DENIED with USER_PERMISSION")
        void testScenarioF_TenantIsolationDefense() {
            String featureKey = "AUTOMATION_WORKFLOWS";
            Long targetCompanyId = 999L;

            doThrow(new TenantAccessViolationException("Access denied: You are not a member of company 999"))
                    .when(billingOwnershipGuard).assertCompanyAccess(auth, targetCompanyId);

            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    featureKey, 2L, targetCompanyId, null, 0L, auth
            );

            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("USER_PERMISSION", decision.getDenialCategory());
            assertEquals("FORBIDDEN_TENANT", decision.getReasonCode());
        }

        @Test
        @DisplayName("Scenario G — Quota limit exceeded: Current usage >= limit -> DENIED with QUOTA_LIMIT")
        void testScenarioG_QuotaLimitReachedDeniesAccess() {
            String featureKey = "JOB_POSTINGS";
            Long companyId = 10L;
            Long billingAccountId = 1L;

            when(featureEvaluationEngine.evaluate(eq(featureKey), any()))
                    .thenReturn(FeatureEvaluationResult.builder().featureKey(featureKey).enabled(true).build());
            when(featureDependencyRepository.findByFeatureCodeAndIsActiveTrue(featureKey))
                    .thenReturn(Collections.emptyList());

            EntitlementDecisionDto entDecision = EntitlementDecisionDto.denied(
                    featureKey,
                    "Active Job Postings",
                    "QUOTA_EXCEEDED",
                    "Quota limit of 15 reached for JOB_POSTINGS (current usage: 15)",
                    EntitlementValueType.NUMERIC,
                    15L,
                    15L,
                    billingAccountId,
                    100L,
                    null,
                    5L,
                    "PLAN"
            );
            when(entitlementEvaluationService.evaluateForTenant(eq(billingAccountId), eq(companyId), eq(featureKey), eq(15L), eq(auth)))
                    .thenReturn(entDecision);

            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    featureKey, 2L, companyId, billingAccountId, 15L, auth
            );

            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("QUOTA_LIMIT", decision.getDenialCategory());
            assertEquals("QUOTA_EXCEEDED", decision.getReasonCode());
        }

        @Test
        @DisplayName("Scenario H — Unauthenticated user: Missing auth -> DENIED with USER_PERMISSION")
        void testScenarioH_UnauthenticatedAccessDenies() {
            CompositeFeatureDecisionDto decision = unifiedFeatureAccessService.evaluateAccess(
                    "ANY_FEATURE", null, 10L, 1L, 0L, null
            );

            assertFalse(decision.isAllowed());
            assertEquals("USER_PERMISSION", decision.getDenialCategory());
            assertEquals("UNAUTHENTICATED", decision.getReasonCode());
        }

        @Test
        @DisplayName("EnforceAccess throws FeatureAccessDeniedException when access is denied")
        void testEnforceAccessThrowsExceptionWhenDenied() {
            when(featureEvaluationEngine.evaluate(eq("RESTRICTED_FEATURE"), any()))
                    .thenReturn(FeatureEvaluationResult.builder().featureKey("RESTRICTED_FEATURE").enabled(false).build());

            assertThrows(FeatureAccessDeniedException.class, () ->
                    unifiedFeatureAccessService.enforceAccess("RESTRICTED_FEATURE", 1L, 10L, 1L, 0L, auth)
            );
        }
    }
}
