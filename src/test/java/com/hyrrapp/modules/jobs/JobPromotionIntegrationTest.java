package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.jobs.controller.JobPromotionController;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
import com.hyrrapp.modules.jobs.enums.JobPromotionTier;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.service.JobEntitlementService;
import com.hyrrapp.modules.jobs.service.JobPromotionScheduler;
import com.hyrrapp.modules.jobs.service.JobPromotionService;
import com.hyrrapp.modules.jobs.service.impl.JobPromotionServiceImpl;
import com.hyrrapp.modules.search.service.JobSearchService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive Automated Test Suite for Module 18:
 * Premium/Pro Job Features, Featured Listings & Promotion Controls.
 */
@ExtendWith(MockitoExtension.class)
public class JobPromotionIntegrationTest {

    @Mock private JobPromotionRepository promotionRepository;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private JobEntitlementService entitlementService;
    @Mock private JobSearchService jobSearchService;
    @Mock private JobAuthorizationService jobAuthorizationService;

    private JobPromotionServiceImpl promotionService;
    private JobPromotionScheduler promotionScheduler;
    private JobPromotionController promotionController;

    private final Instant fixedInstant = Instant.parse("2026-10-26T12:00:00Z");
    private final ZoneId zoneId = ZoneId.of("UTC");
    private Clock fixedClock;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(fixedInstant, zoneId);

        promotionService = new JobPromotionServiceImpl(
                promotionRepository,
                jobPostingRepository,
                entitlementService
        );
        promotionService.setClock(fixedClock);

        promotionScheduler = new JobPromotionScheduler(promotionService);
        promotionScheduler.setClock(fixedClock);

        promotionController = new JobPromotionController(promotionService);
        promotionController.setJobAuthorizationService(jobAuthorizationService);
        promotionController.setJobPostingRepository(jobPostingRepository);
    }

    private JobPosting createMockJob(Long id, Long userId, Long companyId, String status) {
        return JobPosting.builder()
                .id(id)
                .userId(userId)
                .companyId(companyId)
                .title("Senior Cloud Architect")
                .company("Acme Corp")
                .status(status)
                .approvalStatus("APPROVED")
                .isFeatured(false)
                .expiresAt(LocalDateTime.now(fixedClock).plusDays(30))
                .build();
    }

    private UserPrincipal createPrincipal(Long id, String email, Role role) {
        return UserPrincipal.builder()
                .id(id)
                .email(email)
                .password("encodedPass")
                .role(role)
                .enabled(true)
                .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role.name())))
                .build();
    }

    // =========================================================================
    // 1. ELIGIBILITY & PLAN ENTITLEMENT RESOLUTION
    // =========================================================================
    @Nested
    @DisplayName("1. Promotion Eligibility & Plan Entitlement Enforcement")
    class EligibilityTests {

        @Test
        @DisplayName("WS18.01: Individual Free plan is ineligible for job promotions")
        void testFreePlanIsIneligibleForPromotions() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));

            JobPostingEntitlementDto freeEntitlement = JobPostingEntitlementDto.builder()
                    .ownerType("INDIVIDUAL")
                    .userId(10L)
                    .planTier("FREE")
                    .planName("Free Plan")
                    .subscriptionStatus("ACTIVE")
                    .build();
            when(entitlementService.resolvePostingEntitlements(10L, null, "user@test.com")).thenReturn(freeEntitlement);

            JobPromotionEligibilityDto eligibility = promotionService.checkEligibility(1L, 10L, null, "user@test.com");

            assertFalse(eligibility.isEligible(), "Free user must not be eligible to promote");
            assertEquals("FEATURE_NOT_INCLUDED_IN_PLAN", eligibility.getBlockReasonCode());
            assertEquals(0, eligibility.getMaxPromotionsAllowed());
            assertEquals(0, eligibility.getRemainingPromotionSlots());
        }

        @Test
        @DisplayName("WS18.02: Individual Premium plan includes 1 promotion up to 14 days")
        void testPremiumPlanEligibility() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));
            when(promotionRepository.countByUserIdAndStatus(10L, JobPromotionStatus.ACTIVE)).thenReturn(0L);

            JobPostingEntitlementDto premiumEntitlement = JobPostingEntitlementDto.builder()
                    .ownerType("INDIVIDUAL")
                    .userId(10L)
                    .planTier("PREMIUM")
                    .planName("Premium Plan")
                    .subscriptionStatus("ACTIVE")
                    .build();
            when(entitlementService.resolvePostingEntitlements(10L, null, "user@test.com")).thenReturn(premiumEntitlement);

            JobPromotionEligibilityDto eligibility = promotionService.checkEligibility(1L, 10L, null, "user@test.com");

            assertTrue(eligibility.isEligible());
            assertEquals(1, eligibility.getMaxPromotionsAllowed());
            assertEquals(1, eligibility.getRemainingPromotionSlots());
            assertEquals(14, eligibility.getMaxDurationDays());
            assertNull(eligibility.getBlockReasonCode());
        }

        @Test
        @DisplayName("WS18.03: Individual Pro plan includes up to 3 promotions up to 30 days")
        void testProPlanEligibility() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));
            when(promotionRepository.countByUserIdAndStatus(10L, JobPromotionStatus.ACTIVE)).thenReturn(1L);

            JobPostingEntitlementDto proEntitlement = JobPostingEntitlementDto.builder()
                    .ownerType("INDIVIDUAL")
                    .userId(10L)
                    .planTier("PRO")
                    .planName("Pro Plan")
                    .subscriptionStatus("ACTIVE")
                    .build();
            when(entitlementService.resolvePostingEntitlements(10L, null, "user@test.com")).thenReturn(proEntitlement);

            JobPromotionEligibilityDto eligibility = promotionService.checkEligibility(1L, 10L, null, "user@test.com");

            assertTrue(eligibility.isEligible());
            assertEquals(3, eligibility.getMaxPromotionsAllowed());
            assertEquals(1, eligibility.getActivePromotionsCount());
            assertEquals(2, eligibility.getRemainingPromotionSlots());
            assertEquals(30, eligibility.getMaxDurationDays());
        }

        @Test
        @DisplayName("WS18.04: Draft or inactive job cannot be promoted")
        void testDraftJobCannotBePromoted() {
            JobPosting job = createMockJob(1L, 10L, null, "DRAFT");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));

            JobPostingEntitlementDto proEntitlement = JobPostingEntitlementDto.builder()
                    .ownerType("INDIVIDUAL")
                    .userId(10L)
                    .planTier("PRO")
                    .planName("Pro Plan")
                    .build();
            when(entitlementService.resolvePostingEntitlements(10L, null, "user@test.com")).thenReturn(proEntitlement);

            JobPromotionEligibilityDto eligibility = promotionService.checkEligibility(1L, 10L, null, "user@test.com");

            assertFalse(eligibility.isEligible());
            assertEquals("JOB_NOT_PUBLICLY_ACTIVE", eligibility.getBlockReasonCode());
        }

        @Test
        @DisplayName("WS18.05: Quota exceeded blocks further promotion activation")
        void testQuotaExceededBlocksPromotion() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));
            when(promotionRepository.countByUserIdAndStatus(10L, JobPromotionStatus.ACTIVE)).thenReturn(1L);

            JobPostingEntitlementDto premiumEntitlement = JobPostingEntitlementDto.builder()
                    .ownerType("INDIVIDUAL")
                    .userId(10L)
                    .planTier("PREMIUM")
                    .planName("Premium Plan")
                    .build();
            when(entitlementService.resolvePostingEntitlements(10L, null, "user@test.com")).thenReturn(premiumEntitlement);

            JobPromotionEligibilityDto eligibility = promotionService.checkEligibility(1L, 10L, null, "user@test.com");

            assertFalse(eligibility.isEligible());
            assertEquals("PROMOTION_QUOTA_EXHAUSTED", eligibility.getBlockReasonCode());
            assertEquals(0, eligibility.getRemainingPromotionSlots());
        }
    }

    // =========================================================================
    // 2. PROMOTION LIFECYCLE & ACTIVATION
    // =========================================================================
    @Nested
    @DisplayName("2. Promotion Lifecycle, Scheduling & State Transitions")
    class LifecycleTests {

        @Test
        @DisplayName("WS18.06: Immediate activation sets status ACTIVE and marks JobPosting isFeatured=true")
        void testImmediatePromotionActivation() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(job));
            when(promotionRepository.findFirstByJobIdAndStatus(1L, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());
            when(promotionRepository.countByUserIdAndStatus(10L, JobPromotionStatus.ACTIVE)).thenReturn(0L);

            JobPostingEntitlementDto entitlement = JobPostingEntitlementDto.builder()
                    .ownerType("INDIVIDUAL")
                    .userId(10L)
                    .planTier("PREMIUM")
                    .planName("Premium Plan")
                    .build();
            when(entitlementService.resolvePostingEntitlements(10L, null, "user@test.com")).thenReturn(entitlement);

            lenient().when(promotionRepository.save(any(JobPromotion.class))).thenAnswer(i -> {
                JobPromotion p = i.getArgument(0);
                p.setId(1001L);
                return p;
            });

            JobPromotionRequest req = JobPromotionRequest.builder()
                    .promotionTier("FEATURED")
                    .durationDays(14)
                    .build();

            JobPromotionResponse res = promotionService.activatePromotion(1L, req, 10L, null, "user@test.com");

            assertEquals(1001L, res.getId());
            assertEquals("ACTIVE", res.getStatus());
            assertTrue(res.getIsActive());
            assertEquals(LocalDateTime.now(fixedClock).plusDays(14), res.getExpiresAt());

            // Assert JobPosting was updated
            assertTrue(job.getIsFeatured());
            assertEquals("FEATURED", job.getPromotionTier());
            assertEquals(LocalDateTime.now(fixedClock).plusDays(14), job.getPromotionExpiresAt());
            verify(jobPostingRepository).save(job);
        }

        @Test
        @DisplayName("WS18.07: Future scheduled promotion sets status SCHEDULED without making job featured yet")
        void testFutureScheduledPromotion() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(job));
            when(promotionRepository.findFirstByJobIdAndStatus(1L, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());
            when(promotionRepository.countByUserIdAndStatus(10L, JobPromotionStatus.ACTIVE)).thenReturn(0L);

            JobPostingEntitlementDto entitlement = JobPostingEntitlementDto.builder()
                    .ownerType("INDIVIDUAL")
                    .userId(10L)
                    .planTier("PRO")
                    .planName("Pro Plan")
                    .build();
            when(entitlementService.resolvePostingEntitlements(10L, null, "user@test.com")).thenReturn(entitlement);

            lenient().when(promotionRepository.save(any(JobPromotion.class))).thenAnswer(i -> {
                JobPromotion p = i.getArgument(0);
                p.setId(1002L);
                return p;
            });

            LocalDateTime futureStart = LocalDateTime.now(fixedClock).plusDays(3);
            JobPromotionRequest req = JobPromotionRequest.builder()
                    .promotionTier("URGENT_HIRING")
                    .durationDays(7)
                    .scheduledStartAt(futureStart)
                    .build();

            JobPromotionResponse res = promotionService.activatePromotion(1L, req, 10L, null, "user@test.com");

            assertEquals(1002L, res.getId());
            assertEquals("SCHEDULED", res.getStatus());
            assertFalse(res.getIsActive());
            assertEquals(futureStart, res.getScheduledStartAt());
            assertEquals(futureStart.plusDays(7), res.getExpiresAt());

            // Assert JobPosting is NOT yet featured
            assertFalse(job.getIsFeatured());
            verify(jobPostingRepository, never()).save(job);
        }

        @Test
        @DisplayName("WS18.08: Scheduler activates due scheduled promotions")
        void testSchedulerActivatesDuePromotions() {
            LocalDateTime now = LocalDateTime.now(fixedClock);
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");

            JobPromotion duePromo = JobPromotion.builder()
                    .id(2001L)
                    .jobId(1L)
                    .status(JobPromotionStatus.SCHEDULED)
                    .promotionTier(JobPromotionTier.FEATURED)
                    .scheduledStartAt(now.minusMinutes(5))
                    .expiresAt(now.plusDays(10))
                    .build();

            when(promotionRepository.findDueScheduledPromotions(now)).thenReturn(List.of(duePromo));
            when(jobPostingRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(job));
            lenient().when(promotionRepository.save(any(JobPromotion.class))).thenAnswer(i -> i.getArgument(0));

            int activated = promotionScheduler.pollAndActivateScheduledPromotions();

            assertEquals(1, activated);
            assertEquals(JobPromotionStatus.ACTIVE, duePromo.getStatus());
            assertEquals(now, duePromo.getActivatedAt());

            // Assert JobPosting became featured
            assertTrue(job.getIsFeatured());
            assertEquals("FEATURED", job.getPromotionTier());
            verify(jobPostingRepository).save(job);
        }

        @Test
        @DisplayName("WS18.09: Scheduler sweeps and expires elapsed promotions")
        void testSchedulerExpiresFinishedPromotions() {
            LocalDateTime now = LocalDateTime.now(fixedClock);
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            job.setIsFeatured(true);
            job.setPromotionTier("FEATURED");
            job.setPromotionExpiresAt(now.minusMinutes(10));

            JobPromotion expiredPromo = JobPromotion.builder()
                    .id(3001L)
                    .jobId(1L)
                    .status(JobPromotionStatus.ACTIVE)
                    .expiresAt(now.minusMinutes(10))
                    .build();

            when(promotionRepository.findExpiredPromotions(now)).thenReturn(List.of(expiredPromo));
            when(jobPostingRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(job));
            when(promotionRepository.findFirstByJobIdAndStatus(1L, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());
            lenient().when(promotionRepository.save(any(JobPromotion.class))).thenAnswer(i -> i.getArgument(0));

            int expired = promotionScheduler.sweepAndExpirePromotions();

            assertEquals(1, expired);
            assertEquals(JobPromotionStatus.EXPIRED, expiredPromo.getStatus());

            // Assert JobPosting lost featured status
            assertFalse(job.getIsFeatured());
            assertNull(job.getPromotionTier());
            assertNull(job.getPromotionExpiresAt());
            verify(jobPostingRepository).save(job);
        }

        @Test
        @DisplayName("WS18.10: Cancellation marks promotion CANCELLED and resets job featured flag")
        void testUserCancelsPromotion() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            job.setIsFeatured(true);
            job.setPromotionTier("FEATURED");

            JobPromotion activePromo = JobPromotion.builder()
                    .id(4001L)
                    .jobId(1L)
                    .userId(10L)
                    .status(JobPromotionStatus.ACTIVE)
                    .expiresAt(LocalDateTime.now(fixedClock).plusDays(5))
                    .build();

            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));
            when(promotionRepository.findByIdForUpdate(4001L)).thenReturn(Optional.of(activePromo));
            lenient().when(promotionRepository.save(any(JobPromotion.class))).thenAnswer(i -> i.getArgument(0));

            JobPromotionResponse res = promotionService.cancelPromotion(1L, 4001L, "Target position filled", "user@test.com", 10L, null);

            assertEquals("CANCELLED", res.getStatus());
            assertEquals("Target position filled", res.getCancelReason());
            assertEquals("user@test.com", res.getCancelledBy());
            assertFalse(job.getIsFeatured());
            assertNull(job.getPromotionTier());
            verify(jobPostingRepository).save(job);
        }

        @Test
        @DisplayName("WS18.11: Duplicate active promotion on the same job is rejected")
        void testDuplicateActivePromotionRejected() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(job));

            JobPromotion existingPromo = JobPromotion.builder()
                    .id(5001L)
                    .jobId(1L)
                    .status(JobPromotionStatus.ACTIVE)
                    .build();
            when(promotionRepository.findFirstByJobIdAndStatus(1L, JobPromotionStatus.ACTIVE)).thenReturn(Optional.of(existingPromo));

            JobPromotionRequest req = JobPromotionRequest.builder().promotionTier("FEATURED").durationDays(14).build();

            assertThrows(DuplicateResourceException.class, () ->
                    promotionService.activatePromotion(1L, req, 10L, null, "user@test.com")
            );
        }
    }

    // =========================================================================
    // 3. TENANT ISOLATION & AUTHORIZATION
    // =========================================================================
    @Nested
    @DisplayName("3. Authorization Boundaries & Cross-Tenant Protection")
    class AuthorizationTests {

        @Test
        @DisplayName("WS18.12: Unauthorized user cannot promote another user's job")
        void testCrossUserPromotionRejected() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));

            // User 99 tries to check eligibility or promote User 10's job
            assertThrows(UnauthorizedException.class, () ->
                    promotionService.checkEligibility(1L, 99L, null, "attacker@test.com")
            );
        }

        @Test
        @DisplayName("WS18.13: Cross-company promotion access is blocked")
        void testCrossCompanyPromotionBlocked() {
            JobPosting companyJob = createMockJob(2L, null, 100L, "ACTIVE");
            when(jobPostingRepository.findById(2L)).thenReturn(Optional.of(companyJob));

            // Company 200 actor tries to promote Company 100 job
            assertThrows(UnauthorizedException.class, () ->
                    promotionService.checkEligibility(2L, null, 200L, "actor@othercompany.com")
            );
        }

        @Test
        @DisplayName("WS18.14: Controller verifies JobAuthorizationService before promotion")
        void testControllerDelegatesToJobAuthorizationService() {
            JobPosting job = createMockJob(1L, 10L, null, "ACTIVE");
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(job));

            UserPrincipal principal = createPrincipal(10L, "user@test.com", Role.USER);
            doNothing().when(jobAuthorizationService).checkCanPromoteJob(job, principal);

            JobPostingEntitlementDto entitlement = JobPostingEntitlementDto.builder()
                    .ownerType("INDIVIDUAL")
                    .userId(10L)
                    .planTier("PREMIUM")
                    .planName("Premium Plan")
                    .build();
            when(entitlementService.resolvePostingEntitlements(10L, null, "user@test.com")).thenReturn(entitlement);

            ResponseEntity<com.hyrrapp.common.api.ApiResponse<JobPromotionEligibilityDto>> response =
                    promotionController.checkEligibility(1L, null, principal);

            assertNotNull(response.getBody());
            verify(jobAuthorizationService).checkCanPromoteJob(job, principal);
        }
    }

    // =========================================================================
    // 4. IDEMPOTENCY & ENGAGEMENT METRICS
    // =========================================================================
    @Nested
    @DisplayName("4. Concurrency, Idempotency & Engagement Tracking")
    class MetricsAndIdempotencyTests {

        @Test
        @DisplayName("WS18.15: Idempotency key returns previously created promotion without duplicate")
        void testIdempotencyKeyPreventsDuplicateCreation() {
            JobPromotion existingPromo = JobPromotion.builder()
                    .id(7001L)
                    .jobId(1L)
                    .idempotencyKey("promo-idemp-key-xyz")
                    .status(JobPromotionStatus.ACTIVE)
                    .promotionTier(JobPromotionTier.FEATURED)
                    .expiresAt(LocalDateTime.now(fixedClock).plusDays(14))
                    .build();

            when(promotionRepository.findByIdempotencyKey("promo-idemp-key-xyz")).thenReturn(Optional.of(existingPromo));
            when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(createMockJob(1L, 10L, null, "ACTIVE")));

            JobPromotionRequest req = JobPromotionRequest.builder()
                    .promotionTier("FEATURED")
                    .durationDays(14)
                    .idempotencyKey("promo-idemp-key-xyz")
                    .build();

            JobPromotionResponse res = promotionService.activatePromotion(1L, req, 10L, null, "user@test.com");

            assertEquals(7001L, res.getId());
            assertEquals("ACTIVE", res.getStatus());
            // Verify save was not called again
            verify(promotionRepository, never()).save(any(JobPromotion.class));
        }

        @Test
        @DisplayName("WS18.16: Impression and click metrics increment correctly")
        void testImpressionAndClickMetricsTracking() {
            JobPromotion promo = JobPromotion.builder()
                    .id(8001L)
                    .jobId(1L)
                    .impressionsCount(5)
                    .clicksCount(2)
                    .build();

            when(promotionRepository.findById(8001L)).thenReturn(Optional.of(promo));
            lenient().when(promotionRepository.save(any(JobPromotion.class))).thenAnswer(i -> i.getArgument(0));

            promotionService.recordImpression(8001L);
            assertEquals(6, promo.getImpressionsCount());

            promotionService.recordClick(8001L);
            assertEquals(3, promo.getClicksCount());
        }
    }
}
