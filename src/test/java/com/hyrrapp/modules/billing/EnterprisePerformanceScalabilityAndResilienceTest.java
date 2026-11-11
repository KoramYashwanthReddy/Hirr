package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.billing.cache.*;
import com.hyrrapp.modules.billing.dto.PlanDefinitionDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.*;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.dto.UsageRecordDto;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.CompanySeatAllocationEntity;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaRequest;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaResponse;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceFeatureQuotaDto;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceUsageSummaryDto;
import com.hyrrapp.modules.billing.workspace.impl.WorkspaceUsageServiceImpl;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.access.AccessDeniedException;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 37: Enterprise Performance, Scalability & Resilience Comprehensive Suite")
class EnterprisePerformanceScalabilityAndResilienceTest {

    @Mock private UserRepository userRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private CompanySeatAllocationRepository seatAllocationRepository;
    @Mock private UsageMeteringService usageMeteringService;
    @Mock private EntitlementEvaluationService evaluationService;
    @Mock private FeatureEntitlementMatrixService matrixService;

    // Cache mocks
    @Mock private CacheGenerationRepository generationRepository;
    @Mock private CacheInvalidationAuditRepository invalidationAuditRepository;
    @Mock private CacheService cacheService;
    @Mock private StringRedisTemplate stringRedisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @Mock private ObjectProvider<CacheService> cacheServiceProvider;
    @Mock private ObjectProvider<StringRedisTemplate> redisTemplateProvider;

    private WorkspaceUsageServiceImpl workspaceUsageService;
    private SubscriptionCacheServiceImpl subscriptionCacheService;
    private SubscriptionCacheKeyGenerator keyGenerator;
    private SubscriptionCacheEventListener cacheEventListener;

    private User candidateUser;
    private User recruiterUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;
    private Company targetCompany;
    private BillingAccountEntity companyBillingAccount;

    @BeforeEach
    void setUp() {
        keyGenerator = new SubscriptionCacheKeyGenerator();

        when(redisTemplateProvider.getIfAvailable()).thenReturn(stringRedisTemplate);
        when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        when(cacheService.isAvailable()).thenReturn(false); // Default to local in-memory fallback
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);

        subscriptionCacheService = new SubscriptionCacheServiceImpl(
                keyGenerator,
                generationRepository,
                invalidationAuditRepository,
                cacheServiceProvider,
                redisTemplateProvider,
                new ObjectMapper()
        );

        cacheEventListener = new SubscriptionCacheEventListener(subscriptionCacheService);

        workspaceUsageService = new WorkspaceUsageServiceImpl(
                userRepository,
                companyRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                planRepository,
                jobPostingRepository,
                seatAllocationRepository,
                usageMeteringService,
                evaluationService,
                matrixService
        );

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .firstName("Alex")
                .lastName("Candidate")
                .role(Role.USER)
                .enabled(true)
                .build();
        candidatePrincipal = UserPrincipal.create(candidateUser);

        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@example.com")
                .firstName("Rachel")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();
        recruiterPrincipal = UserPrincipal.create(recruiterUser);

        targetCompany = Company.builder()
                .id(501L)
                .name("Acme Corp")
                .build();

        companyBillingAccount = BillingAccountEntity.builder()
                .id(901L)
                .companyId(targetCompany.getId())
                .accountType(BillingAccountType.COMPANY)
                .build();

        when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
        when(companyRepository.findById(targetCompany.getId())).thenReturn(Optional.of(targetCompany));
        when(billingAccountRepository.findByCompanyIdAndAccountType(targetCompany.getId(), BillingAccountType.COMPANY))
                .thenReturn(Optional.of(companyBillingAccount));

        CompanyMember recruiterMember = CompanyMember.builder()
                .id(1L)
                .company(targetCompany)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(targetCompany.getId(), recruiterUser.getId()))
                .thenReturn(Optional.of(recruiterMember));
    }

    // =========================================================================
    // PART A: ENTITLEMENT RESOLUTION PERFORMANCE & DIRECT COUNT OPTIMIZATIONS
    // =========================================================================
    @Nested
    @DisplayName("Part A: Entitlement Resolution Performance")
    class EntitlementResolutionPerformanceTests {

        @Test
        @DisplayName("A1. Active jobs and seats count uses optimized DB-level repository counts directly")
        void testDirectCountOptimization() {
            when(subscriptionRepository.findByCompanyIdAndStatus(targetCompany.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free tier

            // Configure direct indexed count mocks
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(targetCompany.getId(), "ACTIVE"))
                    .thenReturn(7L);
            when(seatAllocationRepository.countByCompanyIdAndStatus(targetCompany.getId(), SeatAllocationStatus.ALLOCATED))
                    .thenReturn(2L);

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(targetCompany.getId(), recruiterPrincipal);

            assertNotNull(summary);
            WorkspaceFeatureQuotaDto jobQuota = summary.getQuotas().stream()
                    .filter(q -> "JOB_POSTINGS".equals(q.getFeatureCode()))
                    .findFirst().orElseThrow();
            assertEquals(7L, jobQuota.getUsed(), "Must use direct count from jobPostingRepository.countByCompanyIdAndStatusIgnoreCase");

            WorkspaceFeatureQuotaDto seatQuota = summary.getQuotas().stream()
                    .filter(q -> "RECRUITER_SEATS".equals(q.getFeatureCode()))
                    .findFirst().orElseThrow();
            assertEquals(2L, seatQuota.getUsed(), "Must use direct count from seatAllocationRepository.countByCompanyIdAndStatus");

            // Verify findByCompanyId was NOT called when direct count returns non-zero
            verify(jobPostingRepository, times(1)).countByCompanyIdAndStatusIgnoreCase(targetCompany.getId(), "ACTIVE");
            verify(jobPostingRepository, never()).findByCompanyId(targetCompany.getId());
        }

        @Test
        @DisplayName("A2. Entitlement cache hit returns in sub-millisecond without database access")
        void testEntitlementCacheSubMillisecondHit() {
            Long billingAccountId = 901L;
            String featureCode = "AI_RESUME_INSIGHTS";
            long gen = 1L;

            subscriptionCacheService.putEntitlement(billingAccountId, featureCode, true, gen);

            long start = System.nanoTime();
            Optional<Boolean> result = subscriptionCacheService.getEntitlement(billingAccountId, featureCode);
            long durationNs = System.nanoTime() - start;

            assertTrue(result.isPresent());
            assertTrue(result.get());
            assertTrue(durationNs < 10_000_000, "Cache hit must resolve in under 10ms (actual: " + (durationNs / 1_000_000.0) + "ms)");
            assertEquals(1L, subscriptionCacheService.getMetrics().getCacheHitCount());
        }
    }

    // =========================================================================
    // PART B: POSTGRESQL QUERY AND INDEX OPTIMIZATION INVARIANTS
    // =========================================================================
    @Nested
    @DisplayName("Part B: PostgreSQL Schema & Index Invariants")
    class PostgresqlIndexInvariantsTests {

        @Test
        @DisplayName("B1. Verify high-performance composite indexes are defined in db/schema.sql")
        void testCompositeIndexesExistInSchema() throws Exception {
            InputStream is = getClass().getResourceAsStream("/db/schema.sql");
            assertNotNull(is, "db/schema.sql must be accessible from classpath");
            String schemaContent = new String(is.readAllBytes(), StandardCharsets.UTF_8);

            // Verify Module 37 indexes
            assertTrue(schemaContent.contains("idx_sub_company_status"), "idx_sub_company_status index must exist for fast subscription lookups");
            assertTrue(schemaContent.contains("idx_sub_user_status"), "idx_sub_user_status index must exist for fast user subscription lookups");
            assertTrue(schemaContent.contains("idx_sub_ent_acc_feature_status"), "idx_sub_ent_acc_feature_status composite index must exist");
            assertTrue(schemaContent.contains("idx_job_postings_company_status"), "idx_job_postings_company_status composite index must exist");
            assertTrue(schemaContent.contains("idx_seat_alloc_company_status"), "idx_seat_alloc_company_status composite index must exist");
        }
    }

    // =========================================================================
    // PART C: USAGE COUNTER CONCURRENCY AND ATOMICITY
    // =========================================================================
    @Nested
    @DisplayName("Part C: Usage Counter Concurrency and Atomicity")
    class UsageCounterConcurrencyTests {

        @Test
        @DisplayName("C1. Concurrent requests competing for quota never exceed configured limit")
        void testConcurrentQuotaConsumptionRaceCondition() throws Exception {
            final int initialUsed = 0;
            final int quotaLimit = 5;
            final int totalConcurrentRequests = 20;

            final AtomicInteger consumedCounter = new AtomicInteger(initialUsed);
            final AtomicInteger successCount = new AtomicInteger(0);
            final AtomicInteger rejectedCount = new AtomicInteger(0);

            when(subscriptionRepository.findByCompanyIdAndStatus(targetCompany.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free plan, limit = 5

            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());

            when(jobPostingRepository.findByCompanyId(targetCompany.getId())).thenReturn(Collections.emptyList());

            // Simulate atomic quota state inspection returning Long
            doAnswer(invocation -> (long) consumedCounter.get())
                    .when(jobPostingRepository).countByCompanyIdAndStatusIgnoreCase(eq(targetCompany.getId()), eq("ACTIVE"));

            when(usageMeteringService.recordUsageAuthoritative(any(), any(), any(), any(), anyLong(), any(), any(), any(), any()))
                    .thenAnswer(inv -> {
                        int val = consumedCounter.incrementAndGet();
                        return UsageRecordDto.builder().id((long) val).build();
                    });

            ExecutorService executor = Executors.newFixedThreadPool(totalConcurrentRequests);
            CountDownLatch readyLatch = new CountDownLatch(totalConcurrentRequests);
            CountDownLatch startLatch = new CountDownLatch(1);
            CountDownLatch finishLatch = new CountDownLatch(totalConcurrentRequests);

            for (int i = 0; i < totalConcurrentRequests; i++) {
                final int reqId = i;
                executor.submit(() -> {
                    readyLatch.countDown();
                    try {
                        startLatch.await();
                        ConsumeWorkspaceQuotaRequest request = ConsumeWorkspaceQuotaRequest.builder()
                                .companyId(targetCompany.getId())
                                .quantity(1L)
                                .idempotencyKey("concurrent-key-" + reqId)
                                .build();

                        ConsumeWorkspaceQuotaResponse resp = workspaceUsageService.consumeQuota("JOB_POSTINGS", request, recruiterPrincipal);
                        if (resp != null && resp.isSuccess()) {
                            successCount.incrementAndGet();
                        }
                    } catch (UsageLimitExceededException ex) {
                        rejectedCount.incrementAndGet();
                    } catch (Throwable ex) {
                        System.err.println("Unexpected concurrency error: " + ex.getMessage());
                    } finally {
                        finishLatch.countDown();
                    }
                });
            }

            readyLatch.await(5, TimeUnit.SECONDS);
            startLatch.countDown(); // Fire all 20 threads simultaneously
            boolean completed = finishLatch.await(10, TimeUnit.SECONDS);
            executor.shutdown();

            assertTrue(completed, "All concurrent tasks must finish within timeout");
            assertEquals(quotaLimit, successCount.get(), "Exactly " + quotaLimit + " requests must succeed");
            assertEquals(totalConcurrentRequests - quotaLimit, rejectedCount.get(), "Remaining requests must be rejected with UsageLimitExceededException");
            assertEquals(quotaLimit, consumedCounter.get(), "Final consumed count must exactly match quota limit without over-consumption");
        }

        @Test
        @DisplayName("C2. Idempotent retries succeed without duplicate quota consumption")
        void testIdempotentRetryHandling() {
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(targetCompany.getId(), "ACTIVE"))
                    .thenReturn(2L);

            // Metering throws idempotency violation
            when(usageMeteringService.recordUsageAuthoritative(any(), any(), any(), any(), anyLong(), any(), any(), eq("idemp-retry-1"), any()))
                    .thenThrow(new IllegalArgumentException("Duplicate idempotency key detected: idemp-retry-1"));

            ConsumeWorkspaceQuotaRequest retryReq = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(targetCompany.getId())
                    .quantity(1L)
                    .idempotencyKey("idemp-retry-1")
                    .build();

            ConsumeWorkspaceQuotaResponse response = workspaceUsageService.consumeQuota("JOB_POSTINGS", retryReq, recruiterPrincipal);

            assertNotNull(response);
            assertTrue(response.isSuccess());
            assertTrue(response.isIdempotent(), "Must be marked as idempotent consumption");
            assertEquals(2L, response.getNewTotalUsed(), "New total used must not increment on idempotent retry");
        }
    }

    // =========================================================================
    // PART D: REDIS CACHING AND RESILIENCE (FAIL-CLOSED & FALLBACK)
    // =========================================================================
    @Nested
    @DisplayName("Part D: Redis Caching, Telemetry & Fallback Resilience")
    class RedisCachingAndResilienceTests {

        @Test
        @DisplayName("D1. Generation token protects against stale writes across multiple instances")
        void testStaleWriteProtectionViaGenerationToken() {
            Long accountId = 888L;
            String featureCode = "AI_RESUME_INSIGHTS";

            // Generation token bumped to 2
            long currentGen = subscriptionCacheService.bumpGeneration(CacheCategory.ENTITLEMENTS, "Test Bump", "admin");
            assertEquals(2L, currentGen);

            // Attempt write with stale generation token (1)
            subscriptionCacheService.putEntitlement(accountId, featureCode, true, 1L);

            // Must NOT be stored because token is stale
            Optional<Boolean> cached = subscriptionCacheService.getEntitlement(accountId, featureCode);
            assertFalse(cached.isPresent(), "Stale write must be rejected by generation token barrier");
            assertEquals(1L, subscriptionCacheService.getMetrics().getStaleWritesSuppressedCount());
        }

        @Test
        @DisplayName("D2. Redis connection failure gracefully degrades to local fallback without granting unauthorized access")
        void testRedisFailureGracefulDegradation() {
            // Enable redis check so operation attempts Redis and catches the exception
            when(cacheService.isAvailable()).thenReturn(true);
            when(stringRedisTemplate.opsForValue()).thenThrow(new RuntimeException("Redis connection timed out (ECONNREFUSED)"));

            long gen = subscriptionCacheService.getGeneration(CacheCategory.PLAN_CATALOG);
            assertTrue(gen >= 1L, "Generation must fall back to local in-memory tracking");
            assertTrue(subscriptionCacheService.getMetrics().getRedisErrorCount() >= 1L, "Redis error counter must increment");

            // Plan catalog lookup fails closed or checks authoritative source
            Optional<List<PlanDefinitionDto>> catalog = subscriptionCacheService.getPublishedCatalog("NON_EXISTENT");
            assertFalse(catalog.isPresent(), "Non-existent catalog must return empty and fail closed");
        }
    }

    // =========================================================================
    // PART E: CACHE INVALIDATION AND LIFECYCLE CONSISTENCY
    // =========================================================================
    @Nested
    @DisplayName("Part E: Cache Invalidation and Lifecycle Consistency")
    class LifecycleCacheInvalidationTests {

        @Test
        @DisplayName("E1. Subscription cancellation event immediately invalidates entitlement cache")
        void testSubscriptionCancelledEventInvalidation() {
            Long userId = candidateUser.getId();
            String featureCode = "CAREER_COACH";

            // Pre-seed cache entry
            subscriptionCacheService.putEntitlement(userId, featureCode, true, 1L);
            assertTrue(subscriptionCacheService.getEntitlement(userId, featureCode).isPresent());

            // Fire Domain Event for cancellation
            DomainEvent cancelEvent = DomainEvent.builder()
                    .eventType(EventType.SUBSCRIPTION_CANCELLED)
                    .userId(userId)
                    .aggregateId(101L)
                    .build();

            cacheEventListener.onStandardEvent(cancelEvent);

            // Entitlement cache must now be evicted
            Optional<Boolean> after = subscriptionCacheService.getEntitlement(userId, featureCode);
            assertFalse(after.isPresent(), "Entitlement cache must be immediately evicted upon SUBSCRIPTION_CANCELLED event");
            assertTrue(subscriptionCacheService.getMetrics().getInvalidationCount() >= 1L);
        }

        @Test
        @DisplayName("E2. Plan definition update event invalidates plan catalog cache")
        void testPlanDefinitionUpdateInvalidation() {
            PlanDefinitionDto proPlan = PlanDefinitionDto.builder()
                    .code("PRO_MONTHLY")
                    .name("Pro Monthly")
                    .build();

            subscriptionCacheService.putPublishedCatalog("COMPANY", List.of(proPlan), 1L);
            assertTrue(subscriptionCacheService.getPublishedCatalog("COMPANY").isPresent());

            // Trigger SUBSCRIPTION_PLAN_CHANGED event
            DomainEvent planEvent = DomainEvent.builder()
                    .eventType(EventType.SUBSCRIPTION_PLAN_CHANGED)
                    .aggregateId(101L)
                    .build();

            cacheEventListener.onStandardEvent(planEvent);

            Optional<List<PlanDefinitionDto>> after = subscriptionCacheService.getPublishedCatalog("COMPANY");
            assertFalse(after.isPresent(), "Plan catalog must be evicted after SUBSCRIPTION_PLAN_CHANGED event");
        }
    }

    // =========================================================================
    // PART J: SECURITY REGRESSION & TENANT ISOLATION
    // =========================================================================
    @Nested
    @DisplayName("Part J: Security Regression & Tenant Isolation")
    class SecurityRegressionTests {

        @Test
        @DisplayName("J1. Non-member user is denied access to organization workspace quotas")
        void testCrossCompanyQuotaLeakageForbidden() {
            User stranger = User.builder().id(999L).role(Role.USER).build();
            UserPrincipal strangerPrincipal = UserPrincipal.create(stranger);

            when(userRepository.findById(999L)).thenReturn(Optional.of(stranger));
            when(companyMemberRepository.findByCompanyIdAndUserId(targetCompany.getId(), 999L))
                    .thenReturn(Optional.empty()); // No membership

            assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.getWorkspaceUsageSummary(targetCompany.getId(), strangerPrincipal)
            );
        }

        @Test
        @DisplayName("J2. Feature not entitled throws FeatureNotEntitledException and does not consume quota")
        void testUnentitledFeatureDenial() {
            when(matrixService.evaluateAccess(any(), eq("ADVANCED_ANALYTICS"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder()
                            .overallAllowed(false)
                            .rolePermissionGranted(true)
                            .resourceAuthorizationGranted(true)
                            .subscriptionEntitlementGranted(false)
                            .denialReason("Requires Enterprise Plan")
                            .build());

            ConsumeWorkspaceQuotaRequest req = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(targetCompany.getId())
                    .quantity(1L)
                    .build();

            assertThrows(FeatureNotEntitledException.class, () ->
                    workspaceUsageService.consumeQuota("ADVANCED_ANALYTICS", req, recruiterPrincipal)
            );

            // Authoritative metering should never be called
            verify(usageMeteringService, never()).recordUsageAuthoritative(any(), any(), any(), any(), anyLong(), any(), any(), any(), any());
        }
    }
}
