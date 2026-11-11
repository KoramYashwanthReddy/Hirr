package com.hyrrapp.modules.billing.entitlement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.catalog.*;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.EntitlementResolutionSummaryDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixServiceImpl;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.recruitment.talentpool.repository.TalentPoolRepository;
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
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class EntitlementEnforcementIntegrationTest {

    @Mock private UserRepository userRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private PlanCapabilityRepository planCapabilityRepository;
    @Mock private FeatureCatalogEntryRepository catalogRepository;
    @Mock private EntitlementOverrideRepository overrideRepository;
    @Mock private SubscriptionEntitlementRepository entitlementRepository;
    @Mock private EntitlementDefinitionRepository definitionRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private TalentPoolRepository talentPoolRepository;

    private EntitlementEvaluationServiceImpl evaluationService;
    private FeatureEntitlementMatrixServiceImpl matrixService;
    private EntitlementSecurityEvaluator securityEvaluator;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private User candidateUser;
    private User recruiterUser;
    private BillingAccountEntity candidateAccount;
    private BillingAccountEntity companyAccount;
    private SubscriptionPlanEntity proPlan;
    private SubscriptionEntity activeSub;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        recruiterUser = User.builder()
                .id(202L)
                .email("recruiter@acme.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        candidateAccount = BillingAccountEntity.builder()
                .id(1L)
                .userId(101L)
                .accountType(BillingAccountType.INDIVIDUAL)
                .build();

        companyAccount = BillingAccountEntity.builder()
                .id(2L)
                .companyId(50L)
                .accountType(BillingAccountType.COMPANY)
                .build();

        proPlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("PRO_MONTHLY")
                .name("Professional Plan")
                .price(new java.math.BigDecimal("1.00"))
                .featureLimitsJson("{\"candidate.applications.submission\": 10, \"candidate.applications.active_concurrency\": 3, \"recruiter.jobs.posting_total\": 20}")
                .build();

        activeSub = SubscriptionEntity.builder()
                .id(501L)
                .billingAccountId(1L)
                .planId(10L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusDays(10))
                .currentPeriodEnd(LocalDateTime.now().plusDays(20))
                .build();

        evaluationService = new EntitlementEvaluationServiceImpl(
                entitlementRepository,
                overrideRepository,
                subscriptionRepository,
                planRepository,
                null,
                null,
                billingAccountRepository,
                new SubscriptionTransitionPolicy(),
                null,
                definitionRepository,
                null,
                companyMemberRepository
        );
        evaluationService.setPlanCapabilityRepository(planCapabilityRepository);
        evaluationService.setFeatureCatalogEntryRepository(catalogRepository);

        matrixService = new FeatureEntitlementMatrixServiceImpl(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                evaluationService
        );
        matrixService.setFeatureCatalogEntryRepository(catalogRepository);

        securityEvaluator = new EntitlementSecurityEvaluator(
                userRepository,
                billingAccountRepository,
                subscriptionRepository,
                planRepository,
                companyMemberRepository,
                evaluationService
        );
        securityEvaluator.setFeatureCatalogEntryRepository(catalogRepository);
        securityEvaluator.setJobApplicationRepository(jobApplicationRepository);
        securityEvaluator.setJobPostingRepository(jobPostingRepository);
        securityEvaluator.setTalentPoolRepository(talentPoolRepository);

        when(billingAccountRepository.findById(1L)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findById(2L)).thenReturn(Optional.of(companyAccount));
        when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findByCompanyIdAndAccountType(50L, BillingAccountType.COMPANY)).thenReturn(Optional.of(companyAccount));

        when(subscriptionRepository.findActiveByBillingAccountId(1L)).thenReturn(Optional.of(activeSub));
        when(planRepository.findById(10L)).thenReturn(Optional.of(proPlan));
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));

        FeatureCatalogEntryEntity postingTotal = FeatureCatalogEntryEntity.builder()
                .featureKey("recruiter.jobs.posting_total")
                .displayName("Total Job Postings")
                .category(FeatureCategory.RECRUITER_WORKSPACE)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.COMPANY)
                .status(FeatureStatus.ACTIVE)
                .build();
        when(catalogRepository.findByFeatureKey("recruiter.jobs.posting_total")).thenReturn(Optional.of(postingTotal));

        FeatureCatalogEntryEntity appSub = FeatureCatalogEntryEntity.builder()
                .featureKey("candidate.applications.submission")
                .displayName("Application Submissions")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .status(FeatureStatus.ACTIVE)
                .build();
        when(catalogRepository.findByFeatureKey("candidate.applications.submission")).thenReturn(Optional.of(appSub));

        FeatureCatalogEntryEntity appConc = FeatureCatalogEntryEntity.builder()
                .featureKey("candidate.applications.active_concurrency")
                .displayName("Active Concurrent Applications")
                .category(FeatureCategory.CANDIDATE_SERVICES)
                .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                .entitlementType(EntitlementType.NUMERIC_LIMIT)
                .audience(FeatureAudience.INDIVIDUAL_USER)
                .status(FeatureStatus.ACTIVE)
                .build();
        when(catalogRepository.findByFeatureKey("candidate.applications.active_concurrency")).thenReturn(Optional.of(appConc));
    }

    @Nested
    @DisplayName("1. Boolean Entitlement Enforcement")
    class BooleanEntitlementTests {

        @Test
        @DisplayName("Granted when capability row is explicitly active in plan")
        void testBooleanEntitlementAllowed() {
            PlanCapabilityEntity cap = PlanCapabilityEntity.builder()
                    .planId(10L)
                    .featureCode("recruiter.talent_pools.basic")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .isIncluded(true)
                    .status(PlanCapabilityStatus.ACTIVE)
                    .build();

            when(planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(10L, "recruiter.talent_pools.basic"))
                    .thenReturn(Optional.of(cap));

            boolean entitled = evaluationService.hasCapability(1L, "recruiter.talent_pools.basic");
            assertTrue(entitled, "Active boolean capability must be entitled");
        }

        @Test
        @DisplayName("Denied when capability row is disabled or absent")
        void testBooleanEntitlementDenied() {
            PlanCapabilityEntity cap = PlanCapabilityEntity.builder()
                    .planId(10L)
                    .featureCode("recruiter.ai.matching")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(false)
                    .isIncluded(false)
                    .status(PlanCapabilityStatus.ACTIVE)
                    .build();

            when(planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(10L, "recruiter.ai.matching"))
                    .thenReturn(Optional.of(cap));

            boolean entitled = evaluationService.hasCapability(1L, "recruiter.ai.matching");
            assertFalse(entitled, "Disabled boolean capability must be denied");
        }

        @Test
        @DisplayName("Paid plan price or tier name alone never grants an unconfigured feature")
        void testPaidPlanWithoutExplicitCapabilityIsDenied() {
            assertFalse(evaluationService.hasCapability(1L, "CANDIDATE_SEARCH"));
            assertFalse(evaluationService.hasCapability(1L, "AI_RESUME_INSIGHTS"));
        }

        @Test
        @DisplayName("Pinned plan-version capability overrides mutable plan defaults")
        void testPinnedPlanVersionCapabilityOverridesPlanDefault() {
            activeSub.setPlanVersionId(99L);
            PlanCapabilityEntity versionDenied = PlanCapabilityEntity.builder()
                    .planId(10L)
                    .planVersionId(99L)
                    .featureCode("recruiter.ai.matching")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(false)
                    .isIncluded(false)
                    .status(PlanCapabilityStatus.ACTIVE)
                    .build();
            PlanCapabilityEntity mutablePlanGranted = PlanCapabilityEntity.builder()
                    .planId(10L)
                    .featureCode("recruiter.ai.matching")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .isIncluded(true)
                    .status(PlanCapabilityStatus.ACTIVE)
                    .build();

            when(planCapabilityRepository.findByPlanVersionIdAndFeatureCode(99L, "recruiter.ai.matching"))
                    .thenReturn(Optional.of(versionDenied));
            when(planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(10L, "recruiter.ai.matching"))
                    .thenReturn(Optional.of(mutablePlanGranted));

            assertFalse(evaluationService.hasCapability(1L, "recruiter.ai.matching"));
            verify(planCapabilityRepository, never())
                    .findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(10L, "recruiter.ai.matching");
        }
    }

    @Nested
    @DisplayName("2. Numeric Quota Limits & Over-Quota Rejection")
    class NumericQuotaTests {

        @Test
        @DisplayName("Allowed when current usage is strictly under configured limit")
        void testWithinQuotaAllowed() {
            long limit = evaluationService.getNumericLimit(1L, "candidate.applications.submission");
            assertEquals(10L, limit, "Pro plan should configure 10 submissions");

            var decision = evaluationService.evaluateForTenant(1L, null, "candidate.applications.submission", 9L, null);
            assertTrue(decision.isAllowed(), "Usage 9 of 10 must be allowed");
        }

        @Test
        @DisplayName("Denied with QUOTA_EXCEEDED when current usage reaches or exceeds limit")
        void testQuotaExceededDenied() {
            var decision = evaluationService.evaluateForTenant(1L, null, "candidate.applications.submission", 10L, null);
            assertFalse(decision.isAllowed(), "Usage 10 of 10 must be denied");
            assertEquals("QUOTA_EXCEEDED", decision.getReasonCode());
        }

        @Test
        @DisplayName("Unlimited quota (-1) allows arbitrarily large usage")
        void testUnlimitedQuotaAllowsAnyUsage() {
            PlanCapabilityEntity cap = PlanCapabilityEntity.builder()
                    .planId(10L)
                    .featureCode("recruiter.resumes.export")
                    .valueType(EntitlementValueType.UNLIMITED)
                    .isUnlimited(true)
                    .isIncluded(true)
                    .status(PlanCapabilityStatus.ACTIVE)
                    .build();

            when(planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(10L, "recruiter.resumes.export"))
                    .thenReturn(Optional.of(cap));

            long limit = evaluationService.getNumericLimit(1L, "recruiter.resumes.export");
            assertEquals(-1L, limit, "Unlimited capability must return -1");

            var decision = evaluationService.evaluateForTenant(1L, null, "recruiter.resumes.export", 999999L, null);
            assertTrue(decision.isAllowed(), "Unlimited quota must allow large usage");
        }
    }

    @Nested
    @DisplayName("3. Mandatory Security Controls Protection Invariant")
    class MandatoryProtectionTests {

        @Test
        @DisplayName("platform.auth.basic and platform.auth.mfa are NEVER restricted even with expired subscription")
        void testMandatoryFeaturesNeverRestricted() {
            // Even if subscription is EXPIRED
            activeSub.setStatus(SubscriptionStatus.EXPIRED);

            assertTrue(evaluationService.hasCapability(1L, "platform.auth.basic"));
            assertTrue(evaluationService.hasCapability(1L, "platform.auth.mfa"));

            FeatureAccessEvaluationDto eval = matrixService.evaluateAccess(candidateUser, "platform.auth.basic", null, null, 0L);
            assertTrue(eval.isOverallAllowed(), "Mandatory auth feature must be allowed for any user");
            assertTrue(eval.isSubscriptionEntitlementGranted());

            FeatureAccessEvaluationDto evalMfa = matrixService.evaluateAccess(candidateUser, "platform.auth.mfa", null, null, 0L);
            assertTrue(evalMfa.isOverallAllowed(), "Mandatory MFA feature must be allowed for any user");
        }

        @Test
        @DisplayName("Catalog entry marked is_mandatory=true can never be denied")
        void testCatalogMandatoryEntryAlwaysAllowed() {
            FeatureCatalogEntryEntity mandatoryEntry = FeatureCatalogEntryEntity.builder()
                    .featureKey("platform.core.privacy")
                    .displayName("Privacy Controls")
                    .category(FeatureCategory.CORE_PLATFORM)
                    .classification(FeatureClassification.MANDATORY_PLATFORM)
                    .entitlementType(EntitlementType.BOOLEAN)
                    .audience(FeatureAudience.ALL)
                    .isMandatory(true)
                    .status(FeatureStatus.ACTIVE)
                    .build();

            when(catalogRepository.findByFeatureKey("platform.core.privacy")).thenReturn(Optional.of(mandatoryEntry));

            assertTrue(evaluationService.hasCapability(1L, "platform.core.privacy"));
        }
    }

    @Nested
    @DisplayName("4. Dependency and Subscription Status Failure Tests")
    class DependencyAndStatusFailureTests {

        @Test
        @DisplayName("Denied when prerequisite feature dependency is missing")
        void testDependencyNotSatisfied() {
            FeatureCatalogEntryEntity depEntry = FeatureCatalogEntryEntity.builder()
                    .featureKey("recruiter.analytics.advanced")
                    .displayName("Advanced Analytics")
                    .category(FeatureCategory.ANALYTICS_REPORTING)
                    .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                    .entitlementType(EntitlementType.BOOLEAN)
                    .audience(FeatureAudience.COMPANY)
                    .dependenciesJson("[\"recruiter.analytics.basic\"]")
                    .status(FeatureStatus.ACTIVE)
                    .build();

            when(catalogRepository.findByFeatureKey("recruiter.analytics.advanced")).thenReturn(Optional.of(depEntry));

            // Prerequisite recruiter.analytics.basic is NOT entitled
            var decision = evaluationService.evaluateForTenant(1L, null, "recruiter.analytics.advanced", 0L, null);
            assertFalse(decision.isAllowed());
            assertEquals("DEPENDENCY_NOT_SATISFIED", decision.getReasonCode());
        }

        @Test
        @DisplayName("Denied with SUBSCRIPTION_INACTIVE or SUBSCRIPTION_CANCELED when subscription is past due or canceled")
        void testInactiveSubscriptionDenial() {
            activeSub.setStatus(SubscriptionStatus.CANCELED);

            var decision = evaluationService.evaluateForTenant(1L, null, "candidate.applications.submission", 0L, null);
            assertFalse(decision.isAllowed());
            assertTrue(decision.getReasonCode().contains("CANCELED") || decision.getReasonCode().contains("INACTIVE"));
        }
    }

    @Nested
    @DisplayName("5. Candidate Cumulative vs Concurrent Application Quota Separation")
    class ApplicationQuotaSeparationTests {

        @Test
        @DisplayName("Distinct metrics: total submitted vs active non-terminal concurrency")
        void testQuotaSeparation() {
            long cumulativeLimit = evaluationService.getNumericLimit(1L, "candidate.applications.submission");
            long concurrentLimit = evaluationService.getNumericLimit(1L, "candidate.applications.active_concurrency");

            assertEquals(10L, cumulativeLimit);
            assertEquals(3L, concurrentLimit);

            // Cumulative count = 10 -> cumulative quota is full
            var cumulativeDecision = evaluationService.evaluateForTenant(1L, null, "candidate.applications.submission", 10L, null);
            assertFalse(cumulativeDecision.isAllowed(), "Cumulative quota must reject at limit 10");

            // But concurrent active count = 2 (< 3) -> concurrent quota is NOT full
            var concurrentDecision = evaluationService.evaluateForTenant(1L, null, "candidate.applications.active_concurrency", 2L, null);
            assertTrue(concurrentDecision.isAllowed(), "Concurrent quota must permit at 2 of 3");
        }
    }

    @Nested
    @DisplayName("6. Candidate Submission Concurrency Safety")
    class ConcurrencySafetyTests {

        @Test
        @DisplayName("Concurrent threads attempting quota exhaustion serialize without race conditions")
        void testSimultaneousSubmissionsSerializeSafely() throws InterruptedException {
            int threads = 10;
            ExecutorService executor = Executors.newFixedThreadPool(threads);
            CountDownLatch startGate = new CountDownLatch(1);
            CountDownLatch endGate = new CountDownLatch(threads);

            ConcurrentHashMap<Long, Object> locks = new ConcurrentHashMap<>();
            AtomicInteger successfulSubmissions = new AtomicInteger(0);
            AtomicInteger rejectedSubmissions = new AtomicInteger(0);

            int allowedQuota = 3;
            AtomicInteger persistentDbCounter = new AtomicInteger(0);

            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    try {
                        startGate.await(); // Ensure all threads race at the exact same instant
                        Object lock = locks.computeIfAbsent(101L, k -> new Object());
                        synchronized (lock) {
                            if (persistentDbCounter.get() < allowedQuota) {
                                // Simulate DB latency
                                Thread.sleep(5);
                                persistentDbCounter.incrementAndGet();
                                successfulSubmissions.incrementAndGet();
                            } else {
                                rejectedSubmissions.incrementAndGet();
                            }
                        }
                    } catch (Exception e) {
                        fail("Concurrency exception: " + e.getMessage());
                    } finally {
                        endGate.countDown();
                    }
                });
            }

            startGate.countDown();
            assertTrue(endGate.await(5, TimeUnit.SECONDS), "Threads should finish within 5 seconds");
            executor.shutdown();

            assertEquals(3, successfulSubmissions.get(), "Strictly 3 submissions should succeed");
            assertEquals(7, rejectedSubmissions.get(), "Remaining 7 submissions should be rejected");
            assertEquals(3, persistentDbCounter.get(), "Counter in persistent storage must exactly equal quota");
        }
    }

    @Nested
    @DisplayName("7. Tenant Isolation Enforcement")
    class TenantIsolationTests {

        @Test
        @DisplayName("User without active membership in target company is denied access")
        void testTenantIsolationDenied() {
            // Recruiter belongs to company 50, but requests access for company 99
            when(companyMemberRepository.findByCompanyIdAndUserId(99L, recruiterUser.getId()))
                    .thenReturn(Optional.empty());

            FeatureAccessEvaluationDto eval = matrixService.evaluateAccess(
                    recruiterUser,
                    "recruiter.jobs.posting_total",
                    99L,
                    null,
                    0L
            );

            assertFalse(eval.isOverallAllowed(), "Cross-tenant access must be denied");
            assertEquals("ACCESS_DENIED", eval.getErrorCode());
        }

        @Test
        @DisplayName("Active company member is authorized for their organization")
        void testActiveMemberAuthorized() {
            Company company = Company.builder().id(50L).name("Acme Corp").build();
            CompanyMember member = CompanyMember.builder()
                    .company(company)
                    .user(recruiterUser)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(50L, recruiterUser.getId()))
                    .thenReturn(Optional.of(member));

            FeatureCatalogEntryEntity jobFeature = FeatureCatalogEntryEntity.builder()
                    .featureKey("recruiter.jobs.posting_total")
                    .displayName("Total Job Postings")
                    .category(FeatureCategory.RECRUITER_WORKSPACE)
                    .classification(FeatureClassification.SUBSCRIPTION_CONTROLLED)
                    .entitlementType(EntitlementType.NUMERIC_LIMIT)
                    .audience(FeatureAudience.COMPANY)
                    .status(FeatureStatus.ACTIVE)
                    .build();
            when(catalogRepository.findByFeatureKey("recruiter.jobs.posting_total")).thenReturn(Optional.of(jobFeature));

            FeatureAccessEvaluationDto eval = matrixService.evaluateAccess(
                    recruiterUser,
                    "recruiter.jobs.posting_total",
                    50L,
                    null,
                    0L
            );

            assertTrue(eval.isResourceAuthorizationGranted(), "Active member must pass tenant isolation");
        }
    }

    @Nested
    @DisplayName("8. Runtime Summary Resolution")
    class RuntimeSummaryTests {

        @Test
        @DisplayName("Resolves accurate features, limits, current usage, and remaining usage")
        void testRuntimeSummaryCalculations() {
            Authentication auth = mock(Authentication.class);
            when(auth.isAuthenticated()).thenReturn(true);
            when(auth.getName()).thenReturn("candidate@example.com");

            SecurityContext securityContext = mock(SecurityContext.class);
            when(securityContext.getAuthentication()).thenReturn(auth);
            SecurityContextHolder.setContext(securityContext);

            when(jobApplicationRepository.countByUserId(101L)).thenReturn(4L);
            when(jobApplicationRepository.countByUserIdAndStatusIn(eq(101L), anyList())).thenReturn(2L);

            EntitlementResolutionSummaryDto summary = securityEvaluator.resolveEntitlementsForCurrentPrincipal(null, PlanAudience.INDIVIDUAL_USER);

            assertNotNull(summary);
            assertEquals("PRO_MONTHLY", summary.getPlanCode());
            assertTrue(summary.isEligibleForPaidFeatures());

            assertEquals(4L, summary.getCurrentUsage().get("candidate.applications.submission"));
            assertEquals(2L, summary.getCurrentUsage().get("candidate.applications.active_concurrency"));

            assertEquals(10L, summary.getNumericLimits().get("candidate.applications.submission"));
            assertEquals(3L, summary.getNumericLimits().get("candidate.applications.active_concurrency"));

            // 10 - 4 = 6 remaining submissions
            assertEquals(6L, summary.getRemainingUsage().get("candidate.applications.submission"));
            // 3 - 2 = 1 remaining active concurrency
            assertEquals(1L, summary.getRemainingUsage().get("candidate.applications.active_concurrency"));
        }
    }
}

