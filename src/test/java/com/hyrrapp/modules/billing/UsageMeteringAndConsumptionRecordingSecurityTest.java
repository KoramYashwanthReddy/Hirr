package com.hyrrapp.modules.billing;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.metering.*;
import com.hyrrapp.modules.billing.metering.dto.*;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 28: Usage Metering & Consumption Recording Engine Security Tests")
public class UsageMeteringAndConsumptionRecordingSecurityTest {

    @Mock
    private UsageMetricRepository usageMetricRepository;

    @Mock
    private UsageRecordRepository usageRecordRepository;

    @Mock
    private UsageAdjustmentRepository usageAdjustmentRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private EntitlementEvaluationService entitlementEvaluationService;

    @Mock
    private Authentication auth;

    private UsageMeteringServiceImpl usageMeteringService;
    private UsageAggregationServiceImpl usageAggregationService;

    private UsageMetricEntity resumeMetric;
    private UsageMetricEntity jobPostingMetric;

    @BeforeEach
    void setUp() {
        usageMeteringService = new UsageMeteringServiceImpl(
                usageMetricRepository,
                usageRecordRepository,
                usageAdjustmentRepository,
                billingAccountRepository,
                subscriptionRepository
        );

        usageAggregationService = new UsageAggregationServiceImpl(
                usageMetricRepository,
                usageRecordRepository,
                usageAdjustmentRepository,
                billingAccountRepository,
                subscriptionRepository,
                planRepository,
                billingOwnershipGuard,
                entitlementEvaluationService
        );

        resumeMetric = UsageMetricEntity.builder()
                .id(1L)
                .metricKey("resume_parses")
                .displayName("Resume Parses Completed")
                .measurementUnit("parses")
                .metricType(UsageMetricType.EVENT_COUNT)
                .aggregationMethod(UsageAggregationMethod.SUM)
                .isBillable(true)
                .isQuotaLimited(true)
                .status(UsageMetricStatus.ACTIVE)
                .build();

        jobPostingMetric = UsageMetricEntity.builder()
                .id(2L)
                .metricKey("job_postings")
                .displayName("Active Job Postings")
                .measurementUnit("postings")
                .metricType(UsageMetricType.GAUGE)
                .aggregationMethod(UsageAggregationMethod.MAX)
                .isBillable(true)
                .isQuotaLimited(true)
                .status(UsageMetricStatus.ACTIVE)
                .build();

        when(usageMetricRepository.findByMetricKey("resume_parses")).thenReturn(Optional.of(resumeMetric));
        when(usageMetricRepository.findByMetricKey("job_postings")).thenReturn(Optional.of(jobPostingMetric));

        when(auth.isAuthenticated()).thenReturn(true);
        when(auth.getName()).thenReturn("admin@company-a.com");
    }

    @Nested
    @DisplayName("Consumption Recording & Idempotency Tests")
    class ConsumptionRecordingTests {

        @Test
        @DisplayName("Scenario A — Successful consumption records authoritative usage")
        void testSuccessfulUsageRecording() {
            RecordUsageRequest req = RecordUsageRequest.builder()
                    .billingAccountId(10L)
                    .companyId(100L)
                    .metricKey("resume_parses")
                    .quantity(BigDecimal.ONE)
                    .sourceType("RESUME_PARSER")
                    .sourceEventId("parse-evt-001")
                    .idempotencyKey("idem-rec-001")
                    .resourceId("resume-99")
                    .build();

            when(usageRecordRepository.findByBillingAccountIdAndMetricKeyAndIdempotencyKey(10L, "resume_parses", "idem-rec-001"))
                    .thenReturn(Optional.empty());

            when(usageRecordRepository.save(any(UsageRecordEntity.class))).thenAnswer(invocation -> {
                UsageRecordEntity e = invocation.getArgument(0);
                e.setId(501L);
                return e;
            });

            UsageRecordDto result = usageMeteringService.recordUsage(req);

            assertNotNull(result);
            assertEquals(501L, result.getId());
            assertEquals("resume_parses", result.getMetricKey());
            assertEquals(BigDecimal.ONE, result.getQuantity());
            assertEquals(UsageRecordStatus.RECORDED, result.getStatus());
            verify(usageRecordRepository).save(any(UsageRecordEntity.class));
        }

        @Test
        @DisplayName("Scenario C — Duplicate request with identical payload returns existing record without double counting")
        void testIdempotentDuplicateReturnsExistingWithoutDoubleCount() {
            UsageRecordEntity existing = UsageRecordEntity.builder()
                    .id(501L)
                    .billingAccountId(10L)
                    .metricKey("resume_parses")
                    .quantity(BigDecimal.ONE)
                    .idempotencyKey("idem-rec-001")
                    .status(UsageRecordStatus.RECORDED)
                    .build();

            when(usageRecordRepository.findByBillingAccountIdAndMetricKeyAndIdempotencyKey(10L, "resume_parses", "idem-rec-001"))
                    .thenReturn(Optional.of(existing));

            RecordUsageRequest duplicateReq = RecordUsageRequest.builder()
                    .billingAccountId(10L)
                    .metricKey("resume_parses")
                    .quantity(BigDecimal.ONE)
                    .idempotencyKey("idem-rec-001")
                    .build();

            UsageRecordDto result = usageMeteringService.recordUsage(duplicateReq);

            assertNotNull(result);
            assertEquals(501L, result.getId());
            verify(usageRecordRepository, never()).save(any());
        }

        @Test
        @DisplayName("Scenario C2 — Conflicting payload with reused idempotency key throws IdempotencyConflictException")
        void testIdempotentConflictThrowsException() {
            UsageRecordEntity existing = UsageRecordEntity.builder()
                    .id(501L)
                    .billingAccountId(10L)
                    .metricKey("resume_parses")
                    .quantity(BigDecimal.ONE)
                    .idempotencyKey("idem-rec-001")
                    .status(UsageRecordStatus.RECORDED)
                    .build();

            when(usageRecordRepository.findByBillingAccountIdAndMetricKeyAndIdempotencyKey(10L, "resume_parses", "idem-rec-001"))
                    .thenReturn(Optional.of(existing));

            RecordUsageRequest conflictingReq = RecordUsageRequest.builder()
                    .billingAccountId(10L)
                    .metricKey("resume_parses")
                    .quantity(BigDecimal.valueOf(5)) // Conflicting quantity!
                    .idempotencyKey("idem-rec-001")
                    .build();

            assertThrows(IdempotencyConflictException.class, () ->
                    usageMeteringService.recordUsage(conflictingReq)
            );
        }

        @Test
        @DisplayName("Scenario H — Inactive metric rejects usage recording with BadRequestException")
        void testInactiveMetricRejectsUsage() {
            UsageMetricEntity inactiveMetric = UsageMetricEntity.builder()
                    .metricKey("deprecated_metric")
                    .status(UsageMetricStatus.INACTIVE)
                    .build();
            when(usageMetricRepository.findByMetricKey("deprecated_metric")).thenReturn(Optional.of(inactiveMetric));

            RecordUsageRequest req = RecordUsageRequest.builder()
                    .billingAccountId(10L)
                    .metricKey("deprecated_metric")
                    .quantity(BigDecimal.ONE)
                    .idempotencyKey("idem-002")
                    .build();

            assertThrows(BadRequestException.class, () ->
                    usageMeteringService.recordUsage(req)
            );
        }
    }

    @Nested
    @DisplayName("Usage Aggregation & Billing Period Tests")
    class UsageAggregationTests {

        @Test
        @DisplayName("Scenario A & E — Aggregates usage strictly within period and factors in adjustments")
        void testAggregateUsageCalculatesAccurately() {
            LocalDateTime start = LocalDateTime.of(2026, 10, 1, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 11, 1, 0, 0);

            when(usageRecordRepository.sumQuantityForPeriod(10L, "resume_parses", start, end, UsageRecordStatus.RECORDED))
                    .thenReturn(BigDecimal.valueOf(25));

            when(usageAdjustmentRepository.sumAdjustmentForPeriod(10L, "resume_parses", start, end, UsageAdjustmentStatus.APPLIED))
                    .thenReturn(BigDecimal.valueOf(-3)); // 3 parses refunded or reversed

            BigDecimal netUsage = usageAggregationService.getAggregateUsage(10L, "resume_parses", start, end);

            assertEquals(BigDecimal.valueOf(22), netUsage);
        }

        @Test
        @DisplayName("Scenario F — Authorized adjustment records audit trail and creates adjustment record")
        void testCreateUsageAdjustment() {
            CreateUsageAdjustmentRequest req = CreateUsageAdjustmentRequest.builder()
                    .billingAccountId(10L)
                    .metricKey("resume_parses")
                    .originalRecordId(501L)
                    .adjustmentQuantity(BigDecimal.valueOf(-2))
                    .reason("Parser failed to extract skills correctly")
                    .build();

            when(usageAdjustmentRepository.save(any(UsageAdjustmentEntity.class))).thenAnswer(inv -> {
                UsageAdjustmentEntity adj = inv.getArgument(0);
                adj.setId(901L);
                return adj;
            });

            UsageRecordEntity origRecord = UsageRecordEntity.builder().id(501L).build();
            when(usageRecordRepository.findById(501L)).thenReturn(Optional.of(origRecord));

            UsageAdjustmentDto dto = usageMeteringService.createAdjustment(req, "admin@hyrrapp.com");

            assertNotNull(dto);
            assertEquals(901L, dto.getId());
            assertEquals(BigDecimal.valueOf(-2), dto.getAdjustmentQuantity());
            assertEquals(UsageAdjustmentStatus.APPLIED, dto.getStatus());
            verify(usageRecordRepository).save(argThat(rec -> rec.getStatus() == UsageRecordStatus.ADJUSTED));
        }

        @Test
        @DisplayName("Scenario I — Quota limits and consumption percentages are accurately evaluated")
        void testAccountUsageSummaryEvaluatesQuota() {
            BillingAccountEntity account = BillingAccountEntity.builder()
                    .id(10L)
                    .companyId(100L)
                    .build();
            when(billingAccountRepository.findById(10L)).thenReturn(Optional.of(account));

            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(77L)
                    .companyId(100L)
                    .planId(5L)
                    .status(SubscriptionStatus.ACTIVE)
                    .startDate(LocalDateTime.of(2026, 10, 1, 0, 0))
                    .renewalDate(LocalDateTime.of(2026, 11, 1, 0, 0))
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(10L))
                    .thenReturn(Optional.of(sub));
            when(subscriptionRepository.findByCompanyIdAndStatus(100L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.of(sub));

            SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                    .id(5L)
                    .name("Pro Business")
                    .code("pro_business")
                    .build();
            when(planRepository.findById(5L)).thenReturn(Optional.of(plan));

            when(usageMetricRepository.findByStatus(UsageMetricStatus.ACTIVE)).thenReturn(List.of(resumeMetric));
            when(usageRecordRepository.sumQuantityForPeriod(eq(10L), eq("resume_parses"), any(), any(), eq(UsageRecordStatus.RECORDED)))
                    .thenReturn(BigDecimal.valueOf(40));

            // Quota limit is 50 parses per month from Module 26
            when(entitlementEvaluationService.getNumericLimit(10L, "RESUME_PARSES")).thenReturn(50L);

            AccountUsageSummaryDto summary = usageAggregationService.getAccountUsageSummary(10L);

            assertNotNull(summary);
            assertEquals("Pro Business", summary.getPlanName());
            assertEquals(1, summary.getMetrics().size());

            MetricUsageSummaryDto metricSummary = summary.getMetrics().get(0);
            assertEquals("resume_parses", metricSummary.getMetricKey());
            assertEquals(BigDecimal.valueOf(40), metricSummary.getCurrentUsage());
            assertEquals(50L, metricSummary.getConfiguredLimit());
            assertEquals(BigDecimal.valueOf(10), metricSummary.getRemainingUsage());
            assertEquals(80.0, metricSummary.getPercentConsumed());
            assertFalse(metricSummary.isQuotaExceeded());
        }
    }

    @Nested
    @DisplayName("Security & Multi-Tenant Isolation Tests")
    class SecurityAndTenantIsolationTests {

        @Test
        @DisplayName("Scenario D — User from Company A cannot query Company B's usage (IDOR Defense)")
        void testCrossTenantUsageAccessDenied() {
            Long foreignCompanyId = 999L;
            doThrow(new TenantAccessViolationException("Access denied: You are not a member of company 999"))
                    .when(billingOwnershipGuard).assertCompanyAccess(auth, foreignCompanyId);

            assertThrows(TenantAccessViolationException.class, () ->
                    usageAggregationService.getTenantUsageSummary(null, foreignCompanyId, auth)
            );
        }

        @Test
        @DisplayName("Scenario D2 — Billing account mismatch with target company is blocked")
        void testBillingAccountTenantMismatchBlocked() {
            BillingAccountEntity accountOfCompanyB = BillingAccountEntity.builder()
                    .id(50L)
                    .companyId(999L) // Belongs to Company 999
                    .build();
            when(billingAccountRepository.findById(50L)).thenReturn(Optional.of(accountOfCompanyB));

            // User passes company 100 check
            // But provides billingAccountId 50 (which belongs to company 999)
            assertThrows(TenantAccessViolationException.class, () ->
                    usageAggregationService.getTenantUsageSummary(50L, 100L, auth)
            );
        }
    }
}
