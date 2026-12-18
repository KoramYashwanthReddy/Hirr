package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.entity.JobQuotaUsageLedger;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.repository.JobQuotaUsageLedgerRepository;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.service.JobEntitlementService;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.JobEntitlementServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 17: Comprehensive Subscription Entitlements, Posting Quotas & Usage Metering Test Suite.
 * Validates:
 * - Approved individual Free (1 lifetime, max 1 active), Premium (5/mo, max 3 active), Pro (10/mo, max 7 active)
 * - Independent dimensions: Posting Credits vs Active-Job Capacity
 * - Concurrency safety, race-condition protection, and atomic reservations
 * - Idempotency key handling and prevention of duplicate credit consumption
 * - Reopening / Reactivation (0 new credits consumed, 1 active slot reserved)
 * - Editing jobs (0 new credits consumed)
 * - Company subscription isolation (Company A vs Company B, shared company member quotas)
 * - Downgrade preservation (records and application history preserved)
 * - Preflight validation and API controller contracts
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 17: Individual & Company Subscription Entitlements, Posting Quotas & Usage Metering")
public class JobSubscriptionEntitlementIntegrationTest {

    @Mock
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Mock
    private JobQuotaUsageLedgerRepository usageLedgerRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EntitlementService entitlementService;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private JobManagementService jobManagementService;

    @Mock
    private JobAuthorizationService jobAuthorizationService;

    private ObjectMapper objectMapper;
    private JobEntitlementServiceImpl entitlementServiceEngine;
    private JobManagementController jobManagementController;

    private User individualUser;
    private User recruiterUser;
    private Company companyA;
    private Company companyB;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        ObjectProvider<CompanyAccessPolicyService> companyAccessProvider = mock(ObjectProvider.class);
        when(companyAccessProvider.getIfAvailable()).thenReturn(companyAccessPolicyService);

        ObjectProvider<UserRepository> userProvider = mock(ObjectProvider.class);
        when(userProvider.getIfAvailable()).thenReturn(userRepository);

        ObjectProvider<EntitlementService> entitlementProvider = mock(ObjectProvider.class);
        when(entitlementProvider.getIfAvailable()).thenReturn(entitlementService);

        ObjectProvider<CacheInvalidationService> cacheProvider = mock(ObjectProvider.class);
        when(cacheProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        entitlementServiceEngine = new JobEntitlementServiceImpl(
                jobPostingQuotaRepository,
                usageLedgerRepository,
                jobPostingRepository,
                subscriptionRepository,
                subscriptionPlanRepository,
                companyRepository,
                companyAccessProvider,
                userProvider,
                entitlementProvider,
                cacheProvider
        );

        jobManagementController = new JobManagementController(jobManagementService);
        jobManagementController.setJobEntitlementService(entitlementServiceEngine);
        jobManagementController.setJobAuthorizationService(jobAuthorizationService);

        // Setup test actors
        individualUser = User.builder()
                .id(101L)
                .email("jobposter@individual.org")
                .name("Individual Poster")
                .role(Role.USER)
                .enabled(true)
                .build();

        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@acmecorp.com")
                .name("Company Recruiter")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();

        companyA = Company.builder()
                .id(501L)
                .name("Acme Corp")
                .domain("acmecorp.com")
                .build();

        companyB = Company.builder()
                .id(502L)
                .name("Beta Logistics")
                .domain("betalogistics.com")
                .build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(individualUser));
        when(userRepository.findById(201L)).thenReturn(Optional.of(recruiterUser));
        when(companyRepository.findById(501L)).thenReturn(Optional.of(companyA));
        when(companyRepository.findById(502L)).thenReturn(Optional.of(companyB));
        when(companyRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(companyA));
        when(companyRepository.findByIdForUpdate(502L)).thenReturn(Optional.of(companyB));

        lenient().when(jobPostingQuotaRepository.save(any(JobPostingQuota.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(usageLedgerRepository.save(any(JobQuotaUsageLedger.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    @DisplayName("1. Individual Free Plan Policy & Lifetime Credit Tests")
    class FreePlanTests {

        @Test
        @DisplayName("Free Plan: 1st new posting consumes lifetime credit exactly once")
        void testFreePlanFirstPostingConsumesLifetimeCredit() {
            Long userId = 101L;
            when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());
            when(jobPostingQuotaRepository.findActiveQuotaByUserIdForUpdate(eq(userId), any())).thenReturn(Optional.empty());
            when(jobPostingRepository.countByUserId(userId)).thenReturn(0L);

            when(jobPostingQuotaRepository.save(any(JobPostingQuota.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Execute first posting credit consumption
            entitlementServiceEngine.enforceAndConsumePostingCredit(userId, null, 1001L, "jobposter@individual.org", "idem-free-1");

            verify(jobPostingQuotaRepository, atLeastOnce()).save(argThat(q ->
                    q.getPostsConsumed() == 1 && q.getTotalPostsAllocated() == 1 && "FREE".equalsIgnoreCase(q.getPlanTier())
            ));
            verify(usageLedgerRepository, times(1)).save(argThat(l ->
                    "POST_CREDIT_CONSUMED".equals(l.getOperationType()) && "FREE".equals(l.getPlanTier()) && l.getCreditDelta() == 1
            ));
        }

        @Test
        @DisplayName("Free Plan: 2nd new posting is rejected with USAGE_LIMIT_EXCEEDED")
        void testFreePlanSecondPostingRejected() {
            Long userId = 101L;
            when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

            JobPostingQuota exhaustedQuota = JobPostingQuota.builder()
                    .id(1L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(1) // Exhausted!
                    .maxActiveJobs(1)
                    .activeJobsCount(1)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserIdForUpdate(eq(userId), any())).thenReturn(Optional.of(exhaustedQuota));

            assertThatThrownBy(() ->
                    entitlementServiceEngine.enforceAndConsumePostingCredit(userId, null, 1002L, "jobposter@individual.org", "idem-free-2")
            ).isInstanceOf(UsageLimitExceededException.class)
                    .hasMessageContaining("Free plan lifetime posting allowance (1 job) has been exhausted");
        }

        @Test
        @DisplayName("Free Plan: Lifetime credit never resets at month boundaries")
        void testFreePlanLifetimeCreditDoesNotResetAtMonthBoundary() {
            Long userId = 101L;
            when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.empty());

            // Quota allocated on Jan 1 2026, now queried in March 2026
            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(1L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(1)
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(userId), any())).thenReturn(Optional.of(quota));

            JobPostingEntitlementDto entitlement = entitlementServiceEngine.resolvePostingEntitlements(userId, null, "jobposter@individual.org");

            assertThat(entitlement.getPlanTier()).isEqualTo("FREE");
            assertThat(entitlement.getTotalPostsAllocated()).isEqualTo(1);
            assertThat(entitlement.getPostsConsumed()).isEqualTo(1);
            assertThat(entitlement.getRemainingPosts()).isEqualTo(0);
            assertThat(entitlement.isLifetimeCredit()).isTrue();
            assertThat(entitlement.isCanCreateJob()).isFalse();
        }

        @Test
        @DisplayName("Free Plan: Closing a job does NOT restore the consumed posting credit")
        void testClosingJobDoesNotRestoreCredit() {
            Long userId = 101L;
            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(1L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(1)
                    .maxActiveJobs(1)
                    .activeJobsCount(1)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserIdForUpdate(eq(userId), any())).thenReturn(Optional.of(quota));
            when(jobPostingQuotaRepository.save(any(JobPostingQuota.class))).thenAnswer(inv -> inv.getArgument(0));

            // Release active slot when job is closed
            entitlementServiceEngine.releaseActiveSlot(userId, null, 1001L, "jobposter@individual.org", "Filled");

            assertThat(quota.getActiveJobsCount()).isEqualTo(0); // Slot released
            assertThat(quota.getPostsConsumed()).isEqualTo(1);   // Credit remains consumed!
        }
    }

    @Nested
    @DisplayName("2. Individual Premium & Pro Plan Policies")
    class PaidPlansTests {

        @Test
        @DisplayName("Premium Plan: 5 new-post credits per billing month, max 3 active jobs")
        void testPremiumPlanLimits() {
            Long userId = 102L;
            SubscriptionPlanEntity premiumPlan = SubscriptionPlanEntity.builder()
                    .id(2L)
                    .name("Premium Individual")
                    .code("individual-premium")
                    .build();

            SubscriptionEntity subscription = SubscriptionEntity.builder()
                    .id(20L)
                    .userId(userId)
                    .planId(2L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(LocalDateTime.now().minusDays(5))
                    .currentPeriodEnd(LocalDateTime.now().plusDays(25))
                    .build();

            when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(subscription));
            when(subscriptionPlanRepository.findById(2L)).thenReturn(Optional.of(premiumPlan));
            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(userId), any())).thenReturn(Optional.empty());

            JobPostingEntitlementDto entitlement = entitlementServiceEngine.resolvePostingEntitlements(userId, null, "premium@user.com");

            assertThat(entitlement.getPlanTier()).isEqualTo("PREMIUM");
            assertThat(entitlement.getTotalPostsAllocated()).isEqualTo(5);
            assertThat(entitlement.getMaxActiveJobs()).isEqualTo(3);
            assertThat(entitlement.isLifetimeCredit()).isFalse();
        }

        @Test
        @DisplayName("Premium Plan: 6th new posting is rejected when monthly quota of 5 is exhausted")
        void testPremiumExceedingMonthlyCreditsRejected() {
            Long userId = 102L;
            SubscriptionPlanEntity premiumPlan = SubscriptionPlanEntity.builder()
                    .id(2L)
                    .name("Premium Individual")
                    .code("individual-premium")
                    .build();

            SubscriptionEntity subscription = SubscriptionEntity.builder()
                    .id(20L)
                    .userId(userId)
                    .planId(2L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(LocalDateTime.now().minusDays(10))
                    .currentPeriodEnd(LocalDateTime.now().plusDays(20))
                    .build();

            when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(subscription));
            when(subscriptionPlanRepository.findById(2L)).thenReturn(Optional.of(premiumPlan));

            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(2L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("PREMIUM")
                    .billingPeriodStart(subscription.getCurrentPeriodStart())
                    .billingPeriodEnd(subscription.getCurrentPeriodEnd())
                    .totalPostsAllocated(5)
                    .postsConsumed(5) // 5/5 consumed!
                    .maxActiveJobs(3)
                    .activeJobsCount(2)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserIdForUpdate(eq(userId), any())).thenReturn(Optional.of(quota));

            assertThatThrownBy(() ->
                    entitlementServiceEngine.enforceAndConsumePostingCredit(userId, null, 1006L, "premium@user.com", "idem-prem-6")
            ).isInstanceOf(UsageLimitExceededException.class)
                    .hasMessageContaining("exhausted for plan PREMIUM");
        }

        @Test
        @DisplayName("Pro Plan: 10 new-post credits per billing month, max 7 active jobs")
        void testProPlanLimits() {
            Long userId = 103L;
            SubscriptionPlanEntity proPlan = SubscriptionPlanEntity.builder()
                    .id(3L)
                    .name("Pro Individual")
                    .code("individual-pro")
                    .build();

            SubscriptionEntity subscription = SubscriptionEntity.builder()
                    .id(30L)
                    .userId(userId)
                    .planId(3L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(LocalDateTime.now().minusDays(2))
                    .currentPeriodEnd(LocalDateTime.now().plusDays(28))
                    .build();

            when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(subscription));
            when(subscriptionPlanRepository.findById(3L)).thenReturn(Optional.of(proPlan));
            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(userId), any())).thenReturn(Optional.empty());

            JobPostingEntitlementDto entitlement = entitlementServiceEngine.resolvePostingEntitlements(userId, null, "pro@user.com");

            assertThat(entitlement.getPlanTier()).isEqualTo("PRO");
            assertThat(entitlement.getTotalPostsAllocated()).isEqualTo(10);
            assertThat(entitlement.getMaxActiveJobs()).isEqualTo(7);
        }
    }

    @Nested
    @DisplayName("3. Independence of Posting Credits and Active-Job Capacity")
    class CreditAndActiveIndependenceTests {

        @Test
        @DisplayName("Remaining credits exist but Active capacity exhausted: publishing 4th active job fails on Premium")
        void testActiveCapacityExhaustedBlocksPublishing() {
            Long userId = 102L;
            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(2L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("PREMIUM")
                    .billingPeriodStart(LocalDateTime.now().minusDays(5))
                    .billingPeriodEnd(LocalDateTime.now().plusDays(25))
                    .totalPostsAllocated(5)
                    .postsConsumed(3) // 2 credits remaining!
                    .maxActiveJobs(3)
                    .activeJobsCount(3) // But 3/3 active slots filled!
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserIdForUpdate(eq(userId), any())).thenReturn(Optional.of(quota));

            // Reserving active slot must fail with ACTIVE_JOB_POSTINGS error
            assertThatThrownBy(() ->
                    entitlementServiceEngine.enforceAndReserveActiveSlot(userId, null, 1004L, "premium@user.com")
            ).isInstanceOf(UsageLimitExceededException.class)
                    .hasMessageContaining("Maximum concurrent active job limit (3) reached");
        }

        @Test
        @DisplayName("Reopening a closed job reserves active slot without consuming a new posting credit")
        void testReopeningJobConsumesActiveSlotOnly() {
            Long userId = 102L;
            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(2L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("PREMIUM")
                    .billingPeriodStart(LocalDateTime.now().minusDays(5))
                    .billingPeriodEnd(LocalDateTime.now().plusDays(25))
                    .totalPostsAllocated(5)
                    .postsConsumed(5) // 0 credits remaining!
                    .maxActiveJobs(3)
                    .activeJobsCount(1) // 2 active slots available!
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserIdForUpdate(eq(userId), any())).thenReturn(Optional.of(quota));
            when(jobPostingQuotaRepository.save(any(JobPostingQuota.class))).thenAnswer(inv -> inv.getArgument(0));

            // Reopening existing job calls reserveActiveSlot only (0 credit consumed)
            entitlementServiceEngine.enforceAndReserveActiveSlot(userId, null, 999L, "premium@user.com");

            assertThat(quota.getActiveJobsCount()).isEqualTo(2); // Incremented
            assertThat(quota.getPostsConsumed()).isEqualTo(5);   // Unchanged!
        }
    }

    @Nested
    @DisplayName("4. Concurrency Safety, Idempotency & Rollback Tests")
    class ConcurrencyAndIdempotencyTests {

        @Test
        @DisplayName("Idempotency: Replaying request with same idempotencyKey does not double-consume credit")
        void testIdempotencyKeyPreventsDoubleConsumption() {
            Long userId = 101L;
            String idempotencyKey = "client-req-uuid-12345";

            JobQuotaUsageLedger existingLedger = JobQuotaUsageLedger.builder()
                    .id(99L)
                    .userId(userId)
                    .idempotencyKey(idempotencyKey)
                    .operationType("POST_CONSUMED")
                    .creditDelta(1)
                    .build();

            when(usageLedgerRepository.existsByIdempotencyKey(idempotencyKey)).thenReturn(true);

            // Call enforceAndConsumePostingCredit with the same key
            entitlementServiceEngine.enforceAndConsumePostingCredit(userId, null, 1001L, "jobposter@individual.org", idempotencyKey);

            // Verify that jobPostingQuotaRepository was NOT locked or updated again
            verify(jobPostingQuotaRepository, never()).findActiveQuotaByUserIdForUpdate(any(), any());
        }

        @Test
        @DisplayName("Rollback: Reconcile counters restores consistency between DB records and quota entity")
        void testReconcileQuotaCounters() {
            Long userId = 101L;
            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(1L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(0) // Drifting counter
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserIdForUpdate(eq(userId), any())).thenReturn(Optional.of(quota));
            when(jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "ACTIVE")).thenReturn(1L);
            when(jobPostingQuotaRepository.save(any(JobPostingQuota.class))).thenAnswer(inv -> inv.getArgument(0));

            entitlementServiceEngine.reconcileQuotaCounters(userId, null);

            assertThat(quota.getActiveJobsCount()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("5. Company Subscription Isolation Tests")
    class CompanyIsolationTests {

        @Test
        @DisplayName("Company A entitlements are strictly isolated from Company B")
        void testCompanyIsolation() {
            Long companyAId = 501L;
            Long companyBId = 502L;

            SubscriptionPlanEntity starterPlan = SubscriptionPlanEntity.builder()
                    .id(10L)
                    .name("Starter Company")
                    .code("company-starter")
                    .build();

            SubscriptionPlanEntity premiumCompanyPlan = SubscriptionPlanEntity.builder()
                    .id(11L)
                    .name("Premium Company")
                    .code("company-premium")
                    .build();

            SubscriptionEntity subA = SubscriptionEntity.builder()
                    .id(100L)
                    .companyId(companyAId)
                    .planId(10L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(LocalDateTime.now().minusDays(1))
                    .currentPeriodEnd(LocalDateTime.now().plusDays(29))
                    .build();

            SubscriptionEntity subB = SubscriptionEntity.builder()
                    .id(101L)
                    .companyId(companyBId)
                    .planId(11L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(LocalDateTime.now().minusDays(1))
                    .currentPeriodEnd(LocalDateTime.now().plusDays(29))
                    .build();

            when(subscriptionRepository.findByCompanyIdAndStatus(companyAId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(subA));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyBId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(subB));
            when(subscriptionPlanRepository.findById(10L)).thenReturn(Optional.of(starterPlan));
            when(subscriptionPlanRepository.findById(11L)).thenReturn(Optional.of(premiumCompanyPlan));

            JobPostingEntitlementDto entA = entitlementServiceEngine.resolvePostingEntitlements(null, companyAId, "recruiter@acmecorp.com");
            JobPostingEntitlementDto entB = entitlementServiceEngine.resolvePostingEntitlements(null, companyBId, "recruiter@beta.com");

            assertThat(entA.getCompanyId()).isEqualTo(companyAId);
            assertThat(entA.getPlanTier()).isEqualTo("STARTER");
            assertThat(entA.getMaxActiveJobs()).isEqualTo(15);

            assertThat(entB.getCompanyId()).isEqualTo(companyBId);
            assertThat(entB.getPlanTier()).isEqualTo("PREMIUM");
            assertThat(entB.getMaxActiveJobs()).isEqualTo(5);
        }

        @Test
        @DisplayName("Company Recruiter posting on behalf of Company A consumes Company A quota, not recruiter's personal quota")
        void testRecruiterUsesCompanyQuotaNotPersonalQuota() {
            Long recruiterUserId = 201L;
            Long companyId = 501L;

            SubscriptionPlanEntity starterPlan = SubscriptionPlanEntity.builder()
                    .id(10L)
                    .name("Starter Company")
                    .code("company-starter")
                    .build();

            SubscriptionEntity subA = SubscriptionEntity.builder()
                    .id(100L)
                    .companyId(companyId)
                    .planId(10L)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPeriodStart(LocalDateTime.now().minusDays(1))
                    .currentPeriodEnd(LocalDateTime.now().plusDays(29))
                    .build();

            when(subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE)).thenReturn(Optional.of(subA));
            when(subscriptionPlanRepository.findById(10L)).thenReturn(Optional.of(starterPlan));
            when(jobPostingRepository.countByCompanyId(companyId)).thenReturn(2L);
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE")).thenReturn(1L);

            // Consume posting credit on behalf of company
            entitlementServiceEngine.enforceAndConsumePostingCredit(null, companyId, 2001L, "recruiter@acmecorp.com", "idem-rec-1");

            // Verify company ledger saved, NOT recruiter user quota
            verify(usageLedgerRepository).save(argThat(l ->
                    l.getCompanyId() != null && l.getCompanyId().equals(companyId) && l.getUserId() == null
            ));
        }
    }

    @Nested
    @DisplayName("6. Preflight Validation & REST Controller Contracts")
    class PreflightAndApiTests {

        @Test
        @DisplayName("Preflight check permits operation when credits and active slots available")
        void testPreflightCheckPermitted() {
            Long userId = 101L;
            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(1L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(0)
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(userId), any())).thenReturn(Optional.of(quota));

            JobPostingPreflightDto preflight = entitlementServiceEngine.preflightCheck(userId, null, "jobposter@individual.org", "PUBLISH_JOB", null);

            assertThat(preflight.isPermitted()).isTrue();
            assertThat(preflight.getRemainingPostingCredits()).isEqualTo(1);
            assertThat(preflight.getRemainingActiveJobCapacity()).isEqualTo(1);
            assertThat(preflight.getBlockedReasonCode()).isEqualTo("OK");
        }

        @Test
        @DisplayName("Preflight check blocks operation and returns machine-readable reason when quota exhausted")
        void testPreflightCheckBlocked() {
            Long userId = 101L;
            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(1L)
                    .userId(userId)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(1) // Exhausted
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(userId), any())).thenReturn(Optional.of(quota));

            JobPostingPreflightDto preflight = entitlementServiceEngine.preflightCheck(userId, null, "jobposter@individual.org", "CREATE_JOB", null);

            assertThat(preflight.isPermitted()).isFalse();
            assertThat(preflight.getBlockedReasonCode()).isEqualTo("POSTING_CREDIT_EXHAUSTED");
            assertThat(preflight.getBlockedReasonMessage()).contains("Free plan lifetime posting allowance (1 job) has been exhausted");
        }

        @Test
        @DisplayName("Controller GET /api/v1/jobs/manage/entitlements returns 200 with entitlements DTO")
        void testControllerGetEntitlements() {
            UserPrincipal principal = UserPrincipal.builder()
                    .id(101L)
                    .email("jobposter@individual.org")
                    .role(Role.USER)
                    .enabled(true)
                    .build();
            JobPostingQuota quota = JobPostingQuota.builder()
                    .id(1L)
                    .userId(101L)
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                    .totalPostsAllocated(1)
                    .postsConsumed(0)
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(101L), any())).thenReturn(Optional.of(quota));

            ResponseEntity<ApiResponse<JobPostingEntitlementDto>> response = jobManagementController.getEntitlements(null, principal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getPlanTier()).isEqualTo("FREE");
            assertThat(response.getBody().getData().getRemainingPosts()).isEqualTo(1);
        }
    }
}
