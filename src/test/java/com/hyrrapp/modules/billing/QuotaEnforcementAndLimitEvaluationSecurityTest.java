package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.UsageMetricEntity;
import com.hyrrapp.modules.billing.metering.UsageMetricRepository;
import com.hyrrapp.modules.billing.quota.*;
import com.hyrrapp.modules.billing.quota.dto.QuotaEvaluationRequest;
import com.hyrrapp.modules.billing.quota.dto.QuotaEvaluationResult;
import com.hyrrapp.modules.billing.quota.dto.QuotaReservationDto;
import com.hyrrapp.modules.billing.quota.dto.QuotaReservationRequest;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 29: Quota Enforcement & Usage Limit Evaluation Engine Tests")
class QuotaEnforcementAndLimitEvaluationSecurityTest {

    @Mock
    private QuotaPolicyRepository quotaPolicyRepository;

    @Mock
    private QuotaReservationRepository quotaReservationRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private UsageMetricRepository usageMetricRepository;

    @Mock
    private UsageAggregationService usageAggregationService;

    @Mock
    private UsageMeteringService usageMeteringService;

    @Mock
    private EntitlementEvaluationService entitlementEvaluationService;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private QuotaEvaluationServiceImpl quotaEvaluationService;

    private BillingAccountEntity account;
    private SubscriptionEntity activeSub;
    private QuotaPolicyEntity resumeQuotaPolicy;
    private UsageMetricEntity resumeMetric;

    @BeforeEach
    void setUp() {
        account = BillingAccountEntity.builder()
                .id(100L)
                .companyId(500L)
                .build();

        activeSub = SubscriptionEntity.builder()
                .id(10L)
                .companyId(500L)
                .planId(2L)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now().minusDays(10))
                .renewalDate(LocalDateTime.now().plusDays(20))
                .build();

        resumeQuotaPolicy = QuotaPolicyEntity.builder()
                .id(1L)
                .metricKey("resume_parses")
                .featureKey("FEATURE_RESUME_PARSING")
                .limitType(QuotaLimitType.COUNT)
                .limitQuantity(BigDecimal.valueOf(10.0000)) // Limit of 10
                .measurementUnit("parses")
                .enforcementMode(QuotaEnforcementMode.RESERVATION)
                .warningThresholdPercent(BigDecimal.valueOf(80.00))
                .status(QuotaPolicyStatus.ACTIVE)
                .build();

        resumeMetric = UsageMetricEntity.builder()
                .id(1L)
                .metricKey("resume_parses")
                .displayName("Resume Parses Completed")
                .measurementUnit("parses")
                .isQuotaLimited(true)
                .build();
    }

    @Nested
    @DisplayName("Mandatory Concurrency Tests: Scenario A (Final Unit of Allowance)")
    class ConcurrencyTests {

        @Test
        @DisplayName("Scenario A: Exactly one of two concurrent requests obtains the final available unit (limit=10, usage=9)")
        void testConcurrentFinalUnitAllowance() throws Exception {
            // Setup account with limit = 10, current usage = 9
            when(billingAccountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(account));
            when(subscriptionRepository.findActiveByBillingAccountId(100L)).thenReturn(Optional.of(activeSub));
            when(quotaPolicyRepository.findAccountOverride(100L, "resume_parses")).thenReturn(Optional.of(resumeQuotaPolicy));
            when(usageAggregationService.getCurrentPeriodUsage(100L, "resume_parses")).thenReturn(BigDecimal.valueOf(9.0000));

            // Thread-safe reservation repository simulation
            // Initially 0 active reservations, first thread succeeds, second sees active reservations = 1 and gets rejected
            AtomicInteger activeResCounter = new AtomicInteger(0);

            when(quotaReservationRepository.findByBillingAccountIdAndMetricKeyAndReservationKey(eq(100L), eq("resume_parses"), anyString()))
                    .thenReturn(Optional.empty());

            when(quotaReservationRepository.sumActiveReservationsForAccountAndMetric(eq(100L), eq("resume_parses"), any()))
                    .thenAnswer(inv -> BigDecimal.valueOf(activeResCounter.get()));

            when(quotaReservationRepository.save(any(QuotaReservationEntity.class)))
                    .thenAnswer(inv -> {
                        QuotaReservationEntity entity = inv.getArgument(0);
                        entity.setId(101L + activeResCounter.get());
                        activeResCounter.incrementAndGet(); // Increment active reservation count
                        return entity;
                    });

            ExecutorService executor = Executors.newFixedThreadPool(2);
            CountDownLatch readyLatch = new CountDownLatch(2);
            CountDownLatch startLatch = new CountDownLatch(1);

            Callable<QuotaReservationDto> task1 = () -> {
                readyLatch.countDown();
                startLatch.await();
                return quotaEvaluationService.reserveQuota(QuotaReservationRequest.builder()
                        .billingAccountId(100L)
                        .companyId(500L)
                        .metricKey("resume_parses")
                        .reservationKey("concurrent-key-1")
                        .requestedQuantity(BigDecimal.ONE)
                        .build(), authentication);
            };

            Callable<QuotaReservationDto> task2 = () -> {
                readyLatch.countDown();
                startLatch.await();
                return quotaEvaluationService.reserveQuota(QuotaReservationRequest.builder()
                        .billingAccountId(100L)
                        .companyId(500L)
                        .metricKey("resume_parses")
                        .reservationKey("concurrent-key-2")
                        .requestedQuantity(BigDecimal.ONE)
                        .build(), authentication);
            };

            Future<QuotaReservationDto> future1 = executor.submit(task1);
            Future<QuotaReservationDto> future2 = executor.submit(task2);

            readyLatch.await(5, TimeUnit.SECONDS);
            startLatch.countDown(); // Fire both threads concurrently

            int successCount = 0;
            int rejectionCount = 0;

            try {
                QuotaReservationDto res1 = future1.get();
                if (res1 != null) successCount++;
            } catch (ExecutionException e) {
                if (e.getCause() instanceof QuotaExceededException) {
                    rejectionCount++;
                }
            }

            try {
                QuotaReservationDto res2 = future2.get();
                if (res2 != null) successCount++;
            } catch (ExecutionException e) {
                if (e.getCause() instanceof QuotaExceededException) {
                    rejectionCount++;
                }
            }

            executor.shutdown();

            assertThat(successCount).isEqualTo(1);
            assertThat(rejectionCount).isEqualTo(1);
            assertThat(activeResCounter.get()).isEqualTo(1); // Exactly 1 unit allocated! Total consumed = 9 + 1 = 10, never 11.
        }
    }

    @Nested
    @DisplayName("Idempotency & Reservation Lifecycle Tests")
    class ReservationLifecycleTests {

        @Test
        @DisplayName("Scenario B: Duplicate reservation replay returns existing reservation without allocating additional units")
        void testDuplicateReservationReplay() {
            when(billingAccountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(account));

            QuotaReservationEntity existing = QuotaReservationEntity.builder()
                    .id(55L)
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .reservationKey("idem-res-001")
                    .reservedQuantity(BigDecimal.ONE)
                    .status(QuotaReservationStatus.RESERVED)
                    .expiresAt(LocalDateTime.now().plusMinutes(10))
                    .build();

            when(quotaReservationRepository.findByBillingAccountIdAndMetricKeyAndReservationKey(100L, "resume_parses", "idem-res-001"))
                    .thenReturn(Optional.of(existing));

            QuotaReservationDto result = quotaEvaluationService.reserveQuota(QuotaReservationRequest.builder()
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .reservationKey("idem-res-001")
                    .requestedQuantity(BigDecimal.ONE)
                    .build(), authentication);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(55L);
            assertThat(result.getStatus()).isEqualTo(QuotaReservationStatus.RESERVED);
            verify(quotaReservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("Scenario C: Reservation commit records authoritative usage through Module 28 and is idempotent")
        void testReservationCommitLifecycle() {
            QuotaReservationEntity reservation = QuotaReservationEntity.builder()
                    .id(77L)
                    .billingAccountId(100L)
                    .companyId(500L)
                    .metricKey("resume_parses")
                    .reservationKey("commit-key-001")
                    .reservedQuantity(BigDecimal.valueOf(2.0000))
                    .status(QuotaReservationStatus.RESERVED)
                    .build();

            when(quotaReservationRepository.findByBillingAccountIdAndMetricKeyAndReservationKey(100L, "resume_parses", "commit-key-001"))
                    .thenReturn(Optional.of(reservation));

            QuotaReservationDto committed = quotaEvaluationService.commitReservation("commit-key-001", 100L, "resume_parses");

            assertThat(committed.getStatus()).isEqualTo(QuotaReservationStatus.COMMITTED);
            verify(usageMeteringService).recordUsage(argThat(req ->
                    req.getBillingAccountId().equals(100L) &&
                    req.getMetricKey().equals("resume_parses") &&
                    req.getQuantity().compareTo(BigDecimal.valueOf(2.0000)) == 0 &&
                    req.getIdempotencyKey().equals("commit-key-001")
            ));

            // Second commit call should be idempotent
            QuotaReservationDto replay = quotaEvaluationService.commitReservation("commit-key-001", 100L, "resume_parses");
            assertThat(replay.getStatus()).isEqualTo(QuotaReservationStatus.COMMITTED);
        }

        @Test
        @DisplayName("Scenario D: Reservation release transitions status to RELEASED and frees reserved allowance")
        void testReservationRelease() {
            QuotaReservationEntity reservation = QuotaReservationEntity.builder()
                    .id(88L)
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .reservationKey("release-key-001")
                    .reservedQuantity(BigDecimal.ONE)
                    .status(QuotaReservationStatus.RESERVED)
                    .build();

            when(quotaReservationRepository.findByBillingAccountIdAndMetricKeyAndReservationKey(100L, "resume_parses", "release-key-001"))
                    .thenReturn(Optional.of(reservation));

            QuotaReservationDto released = quotaEvaluationService.releaseReservation("release-key-001", 100L, "resume_parses", "Client cancelled parse");

            assertThat(released.getStatus()).isEqualTo(QuotaReservationStatus.RELEASED);
            assertThat(reservation.getReleaseReason()).isEqualTo("Client cancelled parse");
        }
    }

    @Nested
    @DisplayName("Evaluation Decisions & Quota Limit Enforcement Tests")
    class QuotaEvaluationDecisionTests {

        @Test
        @DisplayName("Scenario E: Quota exceeded denies operation when usage equals or exceeds configured limit")
        void testQuotaExceededDenial() {
            when(subscriptionRepository.findActiveByBillingAccountId(100L)).thenReturn(Optional.of(activeSub));
            when(entitlementEvaluationService.hasCapability(100L, "FEATURE_RESUME_PARSING")).thenReturn(true);
            when(quotaPolicyRepository.findAccountOverride(100L, "resume_parses")).thenReturn(Optional.of(resumeQuotaPolicy));
            when(usageAggregationService.getCurrentPeriodUsage(100L, "resume_parses")).thenReturn(BigDecimal.valueOf(10.0000)); // Already at limit of 10
            when(quotaReservationRepository.sumActiveReservationsForAccountAndMetric(eq(100L), eq("resume_parses"), any())).thenReturn(BigDecimal.ZERO);

            QuotaEvaluationResult result = quotaEvaluationService.evaluateQuota(QuotaEvaluationRequest.builder()
                    .billingAccountId(100L)
                    .companyId(500L)
                    .metricKey("resume_parses")
                    .requestedQuantity(BigDecimal.ONE)
                    .build(), authentication);

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecision()).isEqualTo(QuotaDecision.DENIED_QUOTA_EXCEEDED);
            assertThat(result.getRemainingAllowance()).isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Scenario F: Feature not entitled denies operation regardless of usage (Module 26 integration)")
        void testFeatureNotEntitledDenial() {
            when(subscriptionRepository.findActiveByBillingAccountId(100L)).thenReturn(Optional.of(activeSub));
            when(entitlementEvaluationService.hasCapability(100L, "FEATURE_AI_SCREENING")).thenReturn(false);
            when(entitlementEvaluationService.hasCapability(100L, "AI_REQUESTS")).thenReturn(false);
            when(usageMetricRepository.findByMetricKey("ai_requests")).thenReturn(Optional.of(UsageMetricEntity.builder()
                    .metricKey("ai_requests")
                    .isQuotaLimited(true)
                    .build()));

            QuotaEvaluationResult result = quotaEvaluationService.evaluateQuota(QuotaEvaluationRequest.builder()
                    .billingAccountId(100L)
                    .companyId(500L)
                    .metricKey("ai_requests")
                    .featureKey("FEATURE_AI_SCREENING")
                    .build(), authentication);

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecision()).isEqualTo(QuotaDecision.DENIED_FEATURE_NOT_ENTITLED);
        }

        @Test
        @DisplayName("Scenario G: Inactive or canceled subscription rejects operation with DENIED_SUBSCRIPTION_INACTIVE")
        void testInactiveSubscriptionDenial() {
            SubscriptionEntity canceledSub = SubscriptionEntity.builder()
                    .id(99L)
                    .status(SubscriptionStatus.CANCELED)
                    .build();

            when(subscriptionRepository.findActiveByBillingAccountId(100L)).thenReturn(Optional.of(canceledSub));

            QuotaEvaluationResult result = quotaEvaluationService.evaluateQuota(QuotaEvaluationRequest.builder()
                    .billingAccountId(100L)
                    .companyId(500L)
                    .metricKey("resume_parses")
                    .build(), authentication);

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecision()).isEqualTo(QuotaDecision.DENIED_SUBSCRIPTION_INACTIVE);
        }

        @Test
        @DisplayName("Scenario H: Near-limit warning is flagged when consumption crosses configured warning threshold")
        void testNearLimitWarning() {
            when(subscriptionRepository.findActiveByBillingAccountId(100L)).thenReturn(Optional.of(activeSub));
            when(entitlementEvaluationService.hasCapability(100L, "FEATURE_RESUME_PARSING")).thenReturn(true);
            when(quotaPolicyRepository.findAccountOverride(100L, "resume_parses")).thenReturn(Optional.of(resumeQuotaPolicy)); // Limit 10, threshold 80%
            when(usageAggregationService.getCurrentPeriodUsage(100L, "resume_parses")).thenReturn(BigDecimal.valueOf(8.5000)); // 85% consumed
            when(quotaReservationRepository.sumActiveReservationsForAccountAndMetric(eq(100L), eq("resume_parses"), any())).thenReturn(BigDecimal.ZERO);

            QuotaEvaluationResult result = quotaEvaluationService.evaluateQuota(QuotaEvaluationRequest.builder()
                    .billingAccountId(100L)
                    .companyId(500L)
                    .metricKey("resume_parses")
                    .requestedQuantity(BigDecimal.valueOf(0.5))
                    .build(), authentication);

            assertThat(result.isAllowed()).isTrue();
            assertThat(result.isNearLimitWarning()).isTrue();
            assertThat(result.getPercentConsumed()).isGreaterThanOrEqualTo(80.0);
        }
    }

    @Nested
    @DisplayName("Security & Tenant Isolation Tests")
    class TenantIsolationTests {

        @Test
        @DisplayName("Scenario I: Cross-tenant access attempt throws TenantAccessViolationException")
        void testCrossTenantAccessViolation() {
            doThrow(new TenantAccessViolationException("Cross-tenant violation"))
                    .when(billingOwnershipGuard).assertCanAccessBillingAccount(any(), eq(999L));

            assertThatThrownBy(() -> quotaEvaluationService.evaluateQuota(QuotaEvaluationRequest.builder()
                    .billingAccountId(999L)
                    .metricKey("resume_parses")
                    .build(), authentication))
                    .isInstanceOf(TenantAccessViolationException.class);
        }
    }
}
