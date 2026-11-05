package com.hyrrapp.notification.enforcement;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.catalog.NotificationFeatureCatalog;
import com.hyrrapp.notification.catalog.NotificationFeatureCatalogImpl;
import com.hyrrapp.notification.catalog.NotificationFeatureId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 28: Comprehensive Test Suite for Notification Entitlement Enforcement,
 * Rate Limiting, and Concurrency-Safe Usage Quotas.
 */
@ExtendWith(MockitoExtension.class)
class Module28NotificationEntitlementAndUsageControlTest {

    private NotificationFeatureCatalog featureCatalog;

    @Mock
    private SubscriptionEntitlementClient entitlementClient;

    @Mock
    private NotificationUsageRecordRepository recordRepository;

    @Mock
    private NotificationUsageReservationRepository reservationRepository;

    private NotificationUsageAccountingService usageAccountingService;
    private NotificationRateLimiter rateLimiter;
    private NotificationRateLimitProperties rateLimitProperties;
    private NotificationEntitlementEnforcer enforcer;
    private NotificationEntitlementController controller;

    @BeforeEach
    void setUp() {
        featureCatalog = new NotificationFeatureCatalogImpl();
        ((NotificationFeatureCatalogImpl) featureCatalog).init();

        usageAccountingService = new NotificationUsageAccountingService(
                recordRepository, reservationRepository, entitlementClient);

        rateLimitProperties = new NotificationRateLimitProperties();
        rateLimiter = new NotificationRateLimiter(null, new BoundedNotificationLocalRateLimiter(500), rateLimitProperties);

        enforcer = new NotificationEntitlementEnforcer(
                featureCatalog, entitlementClient, usageAccountingService, rateLimiter);

        controller = new NotificationEntitlementController(
                enforcer, usageAccountingService, rateLimiter);
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.setTenantId((String) null);
    }

    @Nested
    @DisplayName("1. Entitlement Decision & Subscription Policy Verification")
    class EntitlementPolicyTests {

        @Test
        @DisplayName("Mandatory security notifications must always bypass subscription checks")
        void shouldBypassForMandatorySecurity() {
            NotificationEntitlementDecision decision = enforcer.enforce(
                    NotificationFeatureId.AUTH_ACCOUNT_SECURITY, 100L, 200L, null);

            assertThat(decision.isAllowed()).isTrue();
            assertThat(decision.getReasonCode()).isEqualTo(EntitlementReasonCode.MANDATORY_SECURITY_BYPASS);
            verifyNoInteractions(entitlementClient);
        }

        @Test
        @DisplayName("Should permit standard non-entitlement features without quota consumption")
        void shouldPermitStandardFeatures() {
            NotificationEntitlementDecision decision = enforcer.enforce(
                    NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE, 100L, 201L, null);

            assertThat(decision.isAllowed()).isTrue();
            assertThat(decision.getReasonCode()).isEqualTo(EntitlementReasonCode.ALLOWED);
            assertThat(decision.getReservationId()).isNull();
        }

        @Test
        @DisplayName("Should permit premium feature when entitled and within quota")
        void shouldPermitEntitledFeatureWithQuota() {
            CompanyEntitlementDto ent = CompanyEntitlementDto.builder()
                    .companyId(100L)
                    .activePlan("ENTERPRISE")
                    .subscriptionActive(true)
                    .entitledFeatures(Set.of("ENT_NOTIFICATION_OUTBOUND_WEBHOOK"))
                    .featureQuotas(Map.of("ENT_NOTIFICATION_OUTBOUND_WEBHOOK", 5000))
                    .build();

            when(entitlementClient.resolveCompanyEntitlements(100L)).thenReturn(Optional.of(ent));
            when(recordRepository.findByTenantIdAndFeatureKeyAndPeriodKey(eq(100L), anyString(), anyString()))
                    .thenReturn(Optional.of(NotificationUsageRecord.builder()
                            .tenantId(100L)
                            .featureKey("ENT_NOTIFICATION_OUTBOUND_WEBHOOK")
                            .quotaLimit(5000)
                            .consumedCount(100)
                            .reservedCount(0)
                            .build()));
            when(recordRepository.atomicReserveQuota(eq(100L), anyString(), anyString(), eq(1), any(LocalDateTime.class)))
                    .thenReturn(1);

            NotificationEntitlementDecision decision = enforcer.enforce(
                    NotificationFeatureId.ENTERPRISE_WEBHOOK, 100L, 202L, "idemp-001");

            assertThat(decision.isAllowed()).isTrue();
            assertThat(decision.getReasonCode()).isEqualTo(EntitlementReasonCode.ALLOWED);
            assertThat(decision.getReservationId()).isNotNull();
            assertThat(decision.getActivePlan()).isEqualTo("ENTERPRISE");
        }

        @Test
        @DisplayName("Should deny premium feature when company subscription is inactive")
        void shouldDenyWhenSubscriptionInactive() {
            CompanyEntitlementDto ent = CompanyEntitlementDto.builder()
                    .companyId(100L)
                    .activePlan("EXPIRED_PLAN")
                    .subscriptionActive(false)
                    .entitledFeatures(Set.of("ENT_NOTIFICATION_OUTBOUND_WEBHOOK"))
                    .build();

            when(entitlementClient.resolveCompanyEntitlements(100L)).thenReturn(Optional.of(ent));

            NotificationEntitlementDecision decision = enforcer.enforce(
                    NotificationFeatureId.ENTERPRISE_WEBHOOK, 100L, 203L, null);

            assertThat(decision.isAllowed()).isFalse();
            assertThat(decision.getReasonCode()).isEqualTo(EntitlementReasonCode.SUBSCRIPTION_INACTIVE);
        }

        @Test
        @DisplayName("Should deny premium feature when plan does not include required entitlement")
        void shouldDenyWhenNotEntitledInPlan() {
            CompanyEntitlementDto ent = CompanyEntitlementDto.builder()
                    .companyId(100L)
                    .activePlan("BASIC_STARTER")
                    .subscriptionActive(true)
                    .entitledFeatures(Set.of("ENT_BASIC_IN_APP"))
                    .build();

            when(entitlementClient.resolveCompanyEntitlements(100L)).thenReturn(Optional.of(ent));

            NotificationEntitlementDecision decision = enforcer.enforce(
                    NotificationFeatureId.ENTERPRISE_WEBHOOK, 100L, 204L, null);

            assertThat(decision.isAllowed()).isFalse();
            assertThat(decision.getReasonCode()).isEqualTo(EntitlementReasonCode.FEATURE_NOT_ENTITLED);
        }

        @Test
        @DisplayName("Should deny cross-tenant operations where caller tenant does not match")
        void shouldDenyCrossTenantViolation() {
            InternalTenantContext.setTenantId(500L);

            NotificationEntitlementDecision decision = enforcer.enforce(
                    NotificationFeatureId.ENTERPRISE_WEBHOOK, 999L, 205L, null);

            assertThat(decision.isAllowed()).isFalse();
            assertThat(decision.getReasonCode()).isEqualTo(EntitlementReasonCode.TENANT_CONTEXT_INVALID);
        }
    }

    @Nested
    @DisplayName("2. Rate Limiting Engine & Tier Throttling")
    class RateLimitingTests {

        @Test
        @DisplayName("Requests within rate threshold must be allowed")
        void shouldAllowRequestsWithinLimit() {
            NotificationRateLimitResult result = rateLimiter.evaluateTenantRateLimit(
                    100L, "ENT_NOTIFICATION_OUTBOUND_WEBHOOK", "RATE_LIMIT_WEBHOOK_DISPATCH");

            assertThat(result.isAllowed()).isTrue();
            assertThat(result.getRemaining()).isGreaterThanOrEqualTo(0);
        }

        @Test
        @DisplayName("Burst of requests exceeding threshold must be throttled with reset seconds")
        void shouldThrottleWhenExceedingLimit() {
            String tier = "RATE_LIMIT_TEST";
            rateLimitProperties.getTiers().put(tier, new NotificationRateLimitProperties.TierConfig(3, 60, 1));

            // 3 allowed
            rateLimiter.evaluate("test-key", tier);
            rateLimiter.evaluate("test-key", tier);
            NotificationRateLimitResult third = rateLimiter.evaluate("test-key", tier);
            assertThat(third.isAllowed()).isTrue();

            // 4th rejected
            NotificationRateLimitResult fourth = rateLimiter.evaluate("test-key", tier);
            assertThat(fourth.isAllowed()).isFalse();
            assertThat(fourth.getRemaining()).isEqualTo(0);
            assertThat(fourth.getResetSeconds()).isGreaterThan(0);
        }
    }

    @Nested
    @DisplayName("3. Concurrency-Safe Usage Quotas & Idempotency")
    class ConcurrencyAndQuotaTests {

        @Test
        @DisplayName("Should detect idempotent replay and return existing reservation without consuming quota twice")
        void shouldHandleIdempotentReplay() {
            NotificationUsageReservation existing = NotificationUsageReservation.builder()
                    .reservationId("res-existing-123")
                    .tenantId(100L)
                    .featureKey("ENT_NOTIFICATION_OUTBOUND_WEBHOOK")
                    .idempotencyKey("idemp-unique-1")
                    .status(NotificationUsageReservation.ReservationStatus.RESERVED)
                    .units(1)
                    .build();

            when(reservationRepository.findByTenantIdAndFeatureKeyAndIdempotencyKey(100L, "ENT_NOTIFICATION_OUTBOUND_WEBHOOK", "idemp-unique-1"))
                    .thenReturn(Optional.of(existing));

            UsageReservationResult result = usageAccountingService.reserveUsage(
                    100L, "ENT_NOTIFICATION_OUTBOUND_WEBHOOK", 1, "idemp-unique-1");

            assertThat(result.isReserved()).isTrue();
            assertThat(result.isIdempotentReplay()).isTrue();
            assertThat(result.getReservationId()).isEqualTo("res-existing-123");
            verify(recordRepository, never()).atomicReserveQuota(any(), any(), any(), anyInt(), any());
        }

        @Test
        @DisplayName("Should commit reservation on delivery success and update counters")
        void shouldCommitReservation() {
            NotificationUsageReservation res = NotificationUsageReservation.builder()
                    .reservationId("res-commit-456")
                    .tenantId(100L)
                    .featureKey("ENT_NOTIFICATION_OUTBOUND_WEBHOOK")
                    .status(NotificationUsageReservation.ReservationStatus.RESERVED)
                    .units(1)
                    .build();

            when(reservationRepository.findByReservationId("res-commit-456")).thenReturn(Optional.of(res));

            usageAccountingService.commitUsage("res-commit-456");

            verify(recordRepository).atomicCommitQuota(eq(100L), eq("ENT_NOTIFICATION_OUTBOUND_WEBHOOK"), anyString(), eq(1), any());
            assertThat(res.getStatus()).isEqualTo(NotificationUsageReservation.ReservationStatus.COMMITTED);
        }

        @Test
        @DisplayName("Should release reservation on dispatch failure and return quota")
        void shouldReleaseReservation() {
            NotificationUsageReservation res = NotificationUsageReservation.builder()
                    .reservationId("res-release-789")
                    .tenantId(100L)
                    .featureKey("ENT_NOTIFICATION_OUTBOUND_WEBHOOK")
                    .status(NotificationUsageReservation.ReservationStatus.RESERVED)
                    .units(1)
                    .build();

            when(reservationRepository.findByReservationId("res-release-789")).thenReturn(Optional.of(res));

            usageAccountingService.releaseUsage("res-release-789", "HTTP_500_FAIL");

            verify(recordRepository).atomicReleaseQuota(eq(100L), eq("ENT_NOTIFICATION_OUTBOUND_WEBHOOK"), anyString(), eq(1), any());
            assertThat(res.getStatus()).isEqualTo(NotificationUsageReservation.ReservationStatus.RELEASED);
            assertThat(res.getResolutionReason()).isEqualTo("HTTP_500_FAIL");
        }

        @Test
        @DisplayName("Simulate 20 concurrent threads attempting reservation: exactly permitted count succeeds")
        void shouldPreventCheckThenActRaceConditionConcurrently() throws InterruptedException {
            int totalThreads = 20;
            int availableQuota = 8;
            AtomicInteger remainingCounter = new AtomicInteger(availableQuota);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger deniedCount = new AtomicInteger(0);

            // Mock atomic database reserve call: decrement only if > 0
            when(recordRepository.atomicReserveQuota(any(), any(), any(), anyInt(), any()))
                    .thenAnswer(inv -> {
                        int current = remainingCounter.get();
                        while (current > 0) {
                            if (remainingCounter.compareAndSet(current, current - 1)) {
                                return 1; // Atomic DB update succeeded
                            }
                            current = remainingCounter.get();
                        }
                        return 0; // Quota limit reached in DB
                    });

            when(recordRepository.findByTenantIdAndFeatureKeyAndPeriodKey(any(), any(), any()))
                    .thenReturn(Optional.of(NotificationUsageRecord.builder()
                            .tenantId(100L)
                            .featureKey("ENT_NOTIFICATION_OUTBOUND_WEBHOOK")
                            .quotaLimit(availableQuota)
                            .consumedCount(0)
                            .reservedCount(0)
                            .build()));

            ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
            CountDownLatch latch = new CountDownLatch(totalThreads);

            for (int i = 0; i < totalThreads; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        UsageReservationResult res = usageAccountingService.reserveUsage(
                                100L, "ENT_NOTIFICATION_OUTBOUND_WEBHOOK", 1, "idemp-thread-" + idx);
                        if (res.isReserved()) {
                            successCount.incrementAndGet();
                        } else {
                            deniedCount.incrementAndGet();
                        }
                    } finally {
                        latch.countDown();
                    }
                });
            }

            latch.await(5, TimeUnit.SECONDS);
            executor.shutdown();

            assertThat(successCount.get()).isEqualTo(availableQuota);
            assertThat(deniedCount.get()).isEqualTo(totalThreads - availableQuota);
        }
    }

    @Nested
    @DisplayName("4. Fail-Closed Dependency Behavior")
    class FailureSemanticsTests {

        @Test
        @DisplayName("Authoritative subscription outage must fail closed for commercial features")
        void shouldFailClosedWhenSubscriptionStateUnavailable() {
            when(entitlementClient.resolveCompanyEntitlements(100L)).thenReturn(Optional.empty());

            NotificationEntitlementDecision decision = enforcer.enforce(
                    NotificationFeatureId.ENTERPRISE_WEBHOOK, 100L, 206L, null);

            assertThat(decision.isAllowed()).isFalse();
            assertThat(decision.getReasonCode()).isEqualTo(EntitlementReasonCode.ENTITLEMENT_STATE_UNAVAILABLE);
        }
    }

    @Nested
    @DisplayName("5. REST Controller Contract Integration")
    class RestControllerTests {

        @Test
        @DisplayName("POST /evaluate should return HTTP 200 when allowed")
        void shouldReturn200OnAllowed() {
            NotificationEntitlementController.EvaluateEntitlementRequest req =
                    NotificationEntitlementController.EvaluateEntitlementRequest.builder()
                            .featureId("AUTH_ACCOUNT_SECURITY")
                            .tenantId(100L)
                            .userId(207L)
                            .build();

            ResponseEntity<ApiResponse<NotificationEntitlementController.EntitlementDecisionResponseDto>> resp =
                    controller.evaluateEntitlement(req, null);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody()).isNotNull();
            assertThat(resp.getBody().getData().isAllowed()).isTrue();
        }

        @Test
        @DisplayName("POST /evaluate should return HTTP 403 when feature is not entitled")
        void shouldReturn403OnNotEntitled() {
            when(entitlementClient.resolveCompanyEntitlements(100L)).thenReturn(Optional.of(
                    CompanyEntitlementDto.builder()
                            .companyId(100L)
                            .activePlan("FREE")
                            .subscriptionActive(true)
                            .entitledFeatures(Set.of())
                            .build()));

            NotificationEntitlementController.EvaluateEntitlementRequest req =
                    NotificationEntitlementController.EvaluateEntitlementRequest.builder()
                            .featureId("ENTERPRISE_WEBHOOK")
                            .tenantId(100L)
                            .userId(208L)
                            .build();

            ResponseEntity<ApiResponse<NotificationEntitlementController.EntitlementDecisionResponseDto>> resp =
                    controller.evaluateEntitlement(req, null);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(resp.getBody().getData().isAllowed()).isFalse();
            assertThat(resp.getBody().getData().getReasonCode()).isEqualTo("FEATURE_NOT_ENTITLED");
        }

        @Test
        @DisplayName("GET /usage/{featureKey} should return available quota")
        void shouldReturnUsageStatus() {
            when(recordRepository.findByTenantIdAndFeatureKeyAndPeriodKey(eq(100L), anyString(), anyString()))
                    .thenReturn(Optional.of(NotificationUsageRecord.builder()
                            .tenantId(100L)
                            .featureKey("ENT_NOTIFICATION_OUTBOUND_WEBHOOK")
                            .quotaLimit(10000)
                            .consumedCount(3500)
                            .reservedCount(500)
                            .build()));

            ResponseEntity<ApiResponse<UsageStatusDto>> resp =
                    controller.getUsageStatus("ENT_NOTIFICATION_OUTBOUND_WEBHOOK", 100L);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody().getData().getAvailableQuota()).isEqualTo(6000);
            assertThat(resp.getBody().getData().getConsumedCount()).isEqualTo(3500);
            assertThat(resp.getBody().getData().getReservedCount()).isEqualTo(500);
        }
    }
}

