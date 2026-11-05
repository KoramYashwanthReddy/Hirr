package com.hyrrapp.modules.billing.enforcement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryRepository;
import com.hyrrapp.modules.billing.catalog.FeatureDependencyValidationEngine;
import com.hyrrapp.modules.billing.catalog.SubscriptionFeatureCatalogService;
import com.hyrrapp.modules.billing.controller.RecruitmentEntitlementController;
import com.hyrrapp.modules.billing.dto.contract.FeatureEntitlementDetailDto;
import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;
import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;
import com.hyrrapp.modules.billing.enforcement.aspect.RequireRecruitmentEntitlementAspect;
import com.hyrrapp.modules.billing.enforcement.dto.*;
import com.hyrrapp.modules.billing.enforcement.entity.RecruitmentUsagePeriodEntity;
import com.hyrrapp.modules.billing.enforcement.exception.RecruitmentEntitlementDeniedException;
import com.hyrrapp.modules.billing.enforcement.repository.*;
import com.hyrrapp.modules.billing.enforcement.service.impl.RecruitmentEntitlementEnforcementServiceImpl;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningServiceImpl;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.billing.service.impl.RecruitmentEntitlementEvaluationServiceImpl;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("HirrApp Module 09: Recruitment Entitlements & Subscription Integration Security Tests")
class RecruitmentEntitlementIntegrationSecurityTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanCapabilityRepository capabilityRepository;

    @Mock
    private FeatureCatalogEntryRepository catalogRepository;

    @Mock
    private FeatureDependencyValidationEngine dependencyEngine;

    @Mock
    private SubscriptionFeatureCatalogService catalogService;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private EntitlementSecurityEvaluator entitlementSecurityEvaluator;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private RecruitmentUsagePeriodRepository usagePeriodRepository;

    @Mock
    private RecruitmentQuotaReservationRepository quotaReservationRepository;

    @Mock
    private RecruitmentUsageLedgerRepository usageLedgerRepository;

    @Mock
    private RecruitmentIdempotencyRecordRepository idempotencyRecordRepository;

    @Mock
    private RecruitmentEnforcementAuditRepository auditRepository;

    @Mock
    private SubscriptionEntitlementRepository entitlementRepository;

    @Mock
    private PlanVersionRepository planVersionRepository;

    @Mock
    private Authentication authentication;

    private ObjectMapper objectMapper;
    private RecruitmentEntitlementEvaluationServiceImpl evaluationService;
    private RecruitmentEntitlementEnforcementServiceImpl enforcementService;
    private RequireRecruitmentEntitlementAspect aspect;
    private RecruitmentEntitlementController controller;
    private EntitlementProvisioningServiceImpl provisioningService;

    private static final Long COMPANY_ALPHA = 101L;
    private static final Long COMPANY_BETA = 202L;

    private User recruiterAlpha;
    private User recruiterBeta;
    private Company companyAlphaEntity;
    private Company companyBetaEntity;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        evaluationService = new RecruitmentEntitlementEvaluationServiceImpl(
                subscriptionRepository,
                planRepository,
                capabilityRepository,
                catalogRepository,
                dependencyEngine,
                objectMapper
        );
        ReflectionTestUtils.setField(evaluationService, "redisTemplate", redisTemplate);

        enforcementService = new RecruitmentEntitlementEnforcementServiceImpl(
                evaluationService,
                usagePeriodRepository,
                quotaReservationRepository,
                usageLedgerRepository,
                idempotencyRecordRepository,
                auditRepository,
                objectMapper
        );
        ReflectionTestUtils.setField(enforcementService, "redisTemplate", redisTemplate);

        aspect = new RequireRecruitmentEntitlementAspect(
                entitlementSecurityEvaluator,
                companyMemberRepository,
                enforcementService
        );

        controller = new RecruitmentEntitlementController(
                evaluationService,
                dependencyEngine,
                catalogRepository,
                catalogService,
                billingOwnershipGuard,
                entitlementSecurityEvaluator,
                companyMemberRepository
        );

        provisioningService = new EntitlementProvisioningServiceImpl(
                entitlementRepository,
                subscriptionRepository,
                planRepository,
                planVersionRepository,
                capabilityRepository
        );
        provisioningService.setRecruitmentEntitlementEvaluationService(evaluationService);

        companyAlphaEntity = Company.builder().name("Alpha ATS Corp").build();
        companyAlphaEntity.setId(COMPANY_ALPHA);

        companyBetaEntity = Company.builder().name("Beta ATS Corp").build();
        companyBetaEntity.setId(COMPANY_BETA);

        recruiterAlpha = User.builder()
                .id(1001L)
                .email("recruiter@alpha.com")
                .role(Role.RECRUITER)
                .build();

        recruiterBeta = User.builder()
                .id(2002L)
                .email("recruiter@beta.com")
                .role(Role.RECRUITER)
                .build();

        CompanyMember memberAlpha = CompanyMember.builder()
                .company(companyAlphaEntity)
                .user(recruiterAlpha)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        CompanyMember memberBeta = CompanyMember.builder()
                .company(companyBetaEntity)
                .user(recruiterBeta)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByCompanyIdAndUserId(COMPANY_ALPHA, 1001L)).thenReturn(Optional.of(memberAlpha));
        when(companyMemberRepository.findByCompanyIdAndUserId(COMPANY_BETA, 2002L)).thenReturn(Optional.of(memberBeta));
        when(companyMemberRepository.findByCompanyIdAndUserId(COMPANY_ALPHA, 2002L)).thenReturn(Optional.empty());
        when(companyMemberRepository.findByCompanyIdAndUserId(COMPANY_BETA, 1001L)).thenReturn(Optional.empty());

        when(companyMemberRepository.findByUserId(1001L)).thenReturn(List.of(memberAlpha));
        when(companyMemberRepository.findByUserId(2002L)).thenReturn(List.of(memberBeta));
    }

    private SubscriptionEntity createMockSubscription(Long companyId, String planCode, SubscriptionStatus status, LocalDateTime currentPeriodEnd) {
        Long planId = switch (planCode.toUpperCase()) {
            case "PREMIUM" -> 20L;
            case "PRO" -> 30L;
            default -> 10L;
        };

        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .code(planCode)
                .name(planCode + " Plan")
                .version(1L)
                .build();
        plan.setId(planId);

        when(planRepository.findById(planId)).thenReturn(Optional.of(plan));
        when(planRepository.findByCode(planCode.toLowerCase())).thenReturn(Optional.of(plan));
        when(planRepository.findByCode(planCode)).thenReturn(Optional.of(plan));

        return SubscriptionEntity.builder()
                .id(1L)
                .companyId(companyId)
                .status(status)
                .planId(planId)
                .currentPeriodEnd(currentPeriodEnd)
                .build();
    }

    @Nested
    @DisplayName("1. Canonical Plans Entitlement Matrix Verification")
    class CanonicalPlansMatrixTests {

        @Test
        @DisplayName("FREE Plan: permits APPLICATION_PIPELINE baseline, limits MESSAGING, denies advanced features")
        void testFreePlanEntitlements() {
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of());

            RecruitmentEntitlementEvaluationContractDto contract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);

            assertThat(contract).isNotNull();
            assertThat(contract.getPlanId()).isEqualTo("FREE");

            Map<String, FeatureEntitlementDetailDto> features = contract.getEntitlements();
            assertThat(features.get("APPLICATION_PIPELINE").isEnabled()).isTrue();
            assertThat(features.get("CANDIDATE_RECRUITER_MESSAGING").isEnabled()).isTrue();
            assertThat(features.get("CANDIDATE_RECRUITER_MESSAGING").getNumericLimit()).isEqualTo(10L);

            assertThat(features.get("ADVANCED_SCREENING").isEnabled()).isFalse();
            assertThat(features.get("INTERVIEW_SCHEDULING").isEnabled()).isFalse();
            assertThat(features.get("INTERVIEW_EVALUATION_SCORECARDS").isEnabled()).isFalse();
            assertThat(features.get("HIRING_DECISION_WORKFLOW").isEnabled()).isFalse();
            assertThat(features.get("OFFER_MANAGEMENT").isEnabled()).isFalse();
            assertThat(features.get("RECRUITMENT_ANALYTICS").isEnabled()).isFalse();
        }

        @Test
        @DisplayName("PREMIUM Plan: permits SCREENING, SCHEDULING, SCORECARDS, ANALYTICS, MESSAGING(50), denies PRO workflows")
        void testPremiumPlanEntitlements() {
            SubscriptionEntity sub = createMockSubscription(
                    COMPANY_ALPHA, "PREMIUM", SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(30)
            );
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(sub));

            RecruitmentEntitlementEvaluationContractDto contract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);

            assertThat(contract.getPlanId()).isEqualTo("PREMIUM");
            Map<String, FeatureEntitlementDetailDto> features = contract.getEntitlements();

            assertThat(features.get("APPLICATION_PIPELINE").isEnabled()).isTrue();
            assertThat(features.get("ADVANCED_SCREENING").isEnabled()).isTrue();
            assertThat(features.get("INTERVIEW_SCHEDULING").isEnabled()).isTrue();
            assertThat(features.get("INTERVIEW_EVALUATION_SCORECARDS").isEnabled()).isTrue();
            assertThat(features.get("RECRUITMENT_ANALYTICS").isEnabled()).isTrue();
            assertThat(features.get("CANDIDATE_RECRUITER_MESSAGING").isEnabled()).isTrue();
            assertThat(features.get("CANDIDATE_RECRUITER_MESSAGING").getNumericLimit()).isEqualTo(50L);

            // Pro features denied
            assertThat(features.get("HIRING_DECISION_WORKFLOW").isEnabled()).isFalse();
            assertThat(features.get("OFFER_MANAGEMENT").isEnabled()).isFalse();
        }

        @Test
        @DisplayName("PRO Plan: permits all recruitment features and workflows including OFFER_MANAGEMENT and HIRING_DECISION")
        void testProPlanEntitlements() {
            SubscriptionEntity sub = createMockSubscription(
                    COMPANY_ALPHA, "PRO", SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(30)
            );
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(sub));

            RecruitmentEntitlementEvaluationContractDto contract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);

            assertThat(contract.getPlanId()).isEqualTo("PRO");
            Map<String, FeatureEntitlementDetailDto> features = contract.getEntitlements();

            assertThat(features.get("APPLICATION_PIPELINE").isEnabled()).isTrue();
            assertThat(features.get("ADVANCED_SCREENING").isEnabled()).isTrue();
            assertThat(features.get("INTERVIEW_SCHEDULING").isEnabled()).isTrue();
            assertThat(features.get("INTERVIEW_EVALUATION_SCORECARDS").isEnabled()).isTrue();
            assertThat(features.get("HIRING_DECISION_WORKFLOW").isEnabled()).isTrue();
            assertThat(features.get("OFFER_MANAGEMENT").isEnabled()).isTrue();
            assertThat(features.get("RECRUITMENT_ANALYTICS").isEnabled()).isTrue();
            assertThat(features.get("CANDIDATE_RECRUITER_MESSAGING").isEnabled()).isTrue();
            assertThat(features.get("CANDIDATE_RECRUITER_MESSAGING").getNumericLimit()).isEqualTo(500L);
        }
    }

    @Nested
    @DisplayName("2. Subscription Lifecycle Transitions & Access Enforcement")
    class LifecycleTransitionTests {

        @Test
        @DisplayName("TRIALING status: active trial permits PRO features; expired trial falls back to FREE")
        void testTrialingSubscription() {
            SubscriptionEntity activeTrial = createMockSubscription(
                    COMPANY_ALPHA, "PRO", SubscriptionStatus.TRIALING, null
            );
            activeTrial.setTrialExpirationDate(LocalDateTime.now().plusDays(7));
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(activeTrial));

            RecruitmentEntitlementEvaluationContractDto activeContract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);
            assertThat(activeContract.getPlanId()).isEqualTo("PRO");
            assertThat(activeContract.getEntitlements().get("OFFER_MANAGEMENT").isEnabled()).isTrue();

            // Expired trial
            SubscriptionEntity expiredTrial = createMockSubscription(
                    COMPANY_ALPHA, "PRO", SubscriptionStatus.TRIALING, null
            );
            expiredTrial.setTrialExpirationDate(LocalDateTime.now().minusDays(1));
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(expiredTrial));

            RecruitmentEntitlementEvaluationContractDto expiredContract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);
            assertThat(expiredContract.getPlanId()).isEqualTo("FREE");
            assertThat(expiredContract.getEntitlements().get("OFFER_MANAGEMENT").isEnabled()).isFalse();
            assertThat(expiredContract.getEntitlements().get("APPLICATION_PIPELINE").isEnabled()).isTrue();
        }

        @Test
        @DisplayName("IN_GRACE_PERIOD status: active grace period permits entitlements; expired grace period revokes")
        void testGracePeriodSubscription() {
            SubscriptionEntity activeGrace = createMockSubscription(
                    COMPANY_ALPHA, "PREMIUM", SubscriptionStatus.IN_GRACE_PERIOD, null
            );
            activeGrace.setGracePeriodEndDate(LocalDateTime.now().plusDays(3));
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(activeGrace));

            RecruitmentEntitlementEvaluationContractDto activeContract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);
            assertThat(activeContract.getPlanId()).isEqualTo("PREMIUM");
            assertThat(activeContract.getEntitlements().get("ADVANCED_SCREENING").isEnabled()).isTrue();

            // Expired grace period
            SubscriptionEntity expiredGrace = createMockSubscription(
                    COMPANY_ALPHA, "PREMIUM", SubscriptionStatus.IN_GRACE_PERIOD, null
            );
            expiredGrace.setGracePeriodEndDate(LocalDateTime.now().minusDays(1));
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(expiredGrace));

            RecruitmentEntitlementEvaluationContractDto expiredContract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);
            assertThat(expiredContract.getPlanId()).isEqualTo("FREE");
            assertThat(expiredContract.getEntitlements().get("ADVANCED_SCREENING").isEnabled()).isFalse();
        }

        @Test
        @DisplayName("CANCEL_SCHEDULED status: access maintained before currentPeriodEnd, denied after")
        void testCancelScheduledSubscription() {
            SubscriptionEntity activeCancelScheduled = createMockSubscription(
                    COMPANY_ALPHA, "PRO", SubscriptionStatus.CANCEL_SCHEDULED, LocalDateTime.now().plusDays(5)
            );
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(activeCancelScheduled));

            RecruitmentEntitlementEvaluationContractDto activeContract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);
            assertThat(activeContract.getPlanId()).isEqualTo("PRO");
            assertThat(activeContract.getEntitlements().get("OFFER_MANAGEMENT").isEnabled()).isTrue();

            // Past current period end
            SubscriptionEntity expiredCancelScheduled = createMockSubscription(
                    COMPANY_ALPHA, "PRO", SubscriptionStatus.CANCEL_SCHEDULED, LocalDateTime.now().minusDays(1)
            );
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(expiredCancelScheduled));

            RecruitmentEntitlementEvaluationContractDto expiredContract = evaluationService.evaluateCompanyEntitlements(COMPANY_ALPHA);
            assertThat(expiredContract.getPlanId()).isEqualTo("FREE");
            assertThat(expiredContract.getEntitlements().get("OFFER_MANAGEMENT").isEnabled()).isFalse();
        }
    }

    @Nested
    @DisplayName("3. Multi-Tenant Boundary Isolation & RBAC Security")
    class MultiTenantIsolationTests {

        @Test
        @DisplayName("Cross-tenant access attempt: Recruiter of Company Alpha blocked from accessing Company Beta")
        void testCrossTenantAccessBlocked() {
            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(recruiterAlpha);

            ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
            RequireRecruitmentEntitlement annotation = mock(RequireRecruitmentEntitlement.class);
            when(annotation.value()).thenReturn("ADVANCED_SCREENING");
            when(annotation.companyIdParam()).thenReturn("companyId");
            when(annotation.units()).thenReturn(1L);

            MethodSignature signature = mock(MethodSignature.class);
            when(joinPoint.getSignature()).thenReturn(signature);
            Method mockMethod = SampleSecuredClass.class.getMethods()[0];
            when(signature.getMethod()).thenReturn(mockMethod);
            when(joinPoint.getArgs()).thenReturn(new Object[]{COMPANY_BETA}); // Calling Company Beta!

            assertThatThrownBy(() -> aspect.enforceRecruitmentEntitlement(joinPoint, annotation))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Caller does not belong to target company");
        }

        @Test
        @DisplayName("Unauthenticated caller blocked with UnauthorizedException")
        void testUnauthenticatedCallerBlocked() {
            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(null);

            ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
            RequireRecruitmentEntitlement annotation = mock(RequireRecruitmentEntitlement.class);

            assertThatThrownBy(() -> aspect.enforceRecruitmentEntitlement(joinPoint, annotation))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("Entitled tenant member with RECRUITER role allowed through aspect")
        void testEntitledMemberAllowed() throws Throwable {
            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(recruiterAlpha);

            SubscriptionEntity proSub = createMockSubscription(
                    COMPANY_ALPHA, "PRO", SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(30)
            );
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(proSub));

            ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
            RequireRecruitmentEntitlement annotation = mock(RequireRecruitmentEntitlement.class);
            when(annotation.value()).thenReturn("OFFER_MANAGEMENT");
            when(annotation.companyIdParam()).thenReturn("companyId");
            when(annotation.units()).thenReturn(1L);
            when(annotation.autoReserve()).thenReturn(false);

            MethodSignature signature = mock(MethodSignature.class);
            when(joinPoint.getSignature()).thenReturn(signature);
            Method mockMethod = SampleSecuredClass.class.getMethods()[0];
            when(signature.getMethod()).thenReturn(mockMethod);
            when(joinPoint.getArgs()).thenReturn(new Object[]{COMPANY_ALPHA});
            when(joinPoint.proceed()).thenReturn("SUCCESS");

            Object result = aspect.enforceRecruitmentEntitlement(joinPoint, annotation);
            assertThat(result).isEqualTo("SUCCESS");
        }

        @Test
        @DisplayName("Unentitled tenant member on FREE plan blocked when accessing OFFER_MANAGEMENT")
        void testUnentitledPlanFeatureBlocked() {
            when(entitlementSecurityEvaluator.resolveCurrentUser()).thenReturn(recruiterAlpha);

            // Free plan
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of());

            ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
            RequireRecruitmentEntitlement annotation = mock(RequireRecruitmentEntitlement.class);
            when(annotation.value()).thenReturn("OFFER_MANAGEMENT");
            when(annotation.companyIdParam()).thenReturn("companyId");
            when(annotation.units()).thenReturn(1L);

            MethodSignature signature = mock(MethodSignature.class);
            when(joinPoint.getSignature()).thenReturn(signature);
            Method mockMethod = SampleSecuredClass.class.getMethods()[0];
            when(signature.getMethod()).thenReturn(mockMethod);
            when(joinPoint.getArgs()).thenReturn(new Object[]{COMPANY_ALPHA});

            assertThatThrownBy(() -> aspect.enforceRecruitmentEntitlement(joinPoint, annotation))
                    .isInstanceOf(RecruitmentEntitlementDeniedException.class)
                    .satisfies(ex -> {
                        RecruitmentEntitlementDeniedException denied = (RecruitmentEntitlementDeniedException) ex;
                        assertThat(denied.getReasonCode()).isEqualTo("FEATURE_NOT_ENTITLED");
                    });
        }
    }

    @Nested
    @DisplayName("4. Redis Entitlement Cache Lifecycle & Invalidation")
    class RedisCacheLifecycleTests {

        @Test
        @DisplayName("Cache invalidation clears tenant Redis key on plan changes")
        void testCacheInvalidationOnSubscriptionLifecycleChange() {
            String expectedCacheKey = "recruitment:entitlements:tenant:" + COMPANY_ALPHA;

            evaluationService.invalidateTenantCache(COMPANY_ALPHA);
            verify(redisTemplate).delete(expectedCacheKey);

            // Invalidation triggered via EntitlementProvisioningServiceImpl lifecycle hook
            SubscriptionEntity sub = createMockSubscription(COMPANY_ALPHA, "PRO", SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(30));
            provisioningService.onSubscriptionCancelled(sub, false);

            verify(redisTemplate, times(2)).delete(expectedCacheKey);
        }
    }

    @Nested
    @DisplayName("5. Metered Quotas & Quantitative Reservation Lifecycle")
    class MeteredQuotaLifecycleTests {

        @Test
        @DisplayName("Exceeding metered limit on FREE plan throws RecruitmentQuotaExceededException")
        void testQuotaExceededOnMeteredFeature() {
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of());

            RecruitmentUsagePeriodEntity period = RecruitmentUsagePeriodEntity.builder()
                    .companyId(COMPANY_ALPHA)
                    .featureKey("CANDIDATE_RECRUITER_MESSAGING")
                    .quotaLimit(10L)
                    .committedUsage(10L) // Already consumed all 10 free messages!
                    .activeReservedUsage(0L)
                    .periodStart(Instant.now().minus(5, ChronoUnit.DAYS))
                    .periodEnd(Instant.now().plus(25, ChronoUnit.DAYS))
                    .build();

            when(usagePeriodRepository.findCurrentPeriod(eq(COMPANY_ALPHA), eq("CANDIDATE_RECRUITER_MESSAGING"), any()))
                    .thenReturn(Optional.of(period));

            EnforcementDecisionDto decision = enforcementService.checkEntitlement(
                    COMPANY_ALPHA, "CANDIDATE_RECRUITER_MESSAGING", 1L, UUID.randomUUID().toString()
            );

            assertThat(decision.isAllowed()).isFalse();
            assertThat(decision.getReasonCode()).isEqualTo("QUOTA_EXCEEDED");
        }

        @Test
        @DisplayName("Controller endpoint /api/v1/entitlements/evaluate correctly resolves tenant and returns contract")
        void testControllerEvaluateEndpoint() {
            SubscriptionEntity proSub = createMockSubscription(
                    COMPANY_ALPHA, "PRO", SubscriptionStatus.ACTIVE, LocalDateTime.now().plusDays(30)
            );
            when(subscriptionRepository.findActiveSubscriptionsByCompanyId(COMPANY_ALPHA)).thenReturn(List.of(proSub));

            ResponseEntity<ApiResponse<RecruitmentEntitlementEvaluationContractDto>> response =
                    controller.evaluateEntitlements(COMPANY_ALPHA, authentication);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getPlanId()).isEqualTo("PRO");
            assertThat(response.getBody().getData().getEntitlements().get("OFFER_MANAGEMENT").isEnabled()).isTrue();
        }
    }

    public static class SampleSecuredClass {
        public void executeRecruitmentAction(Long companyId) {}
    }
}
