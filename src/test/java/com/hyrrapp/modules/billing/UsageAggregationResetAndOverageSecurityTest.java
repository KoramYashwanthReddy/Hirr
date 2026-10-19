package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceGenerationRequestDto;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.invoice.service.InvoiceOrchestrationService;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.quota.QuotaPolicyEntity;
import com.hyrrapp.modules.billing.quota.QuotaPolicyRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.controller.CustomerUsagePeriodController;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.usage.*;
import com.hyrrapp.modules.billing.usage.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 30: Usage Aggregation, Reset & Overage Policy Engine Tests")
class UsageAggregationResetAndOverageSecurityTest {

    @Mock
    private UsagePeriodSummaryRepository periodSummaryRepository;

    @Mock
    private UsageRolloverRepository usageRolloverRepository;

    @Mock
    private OveragePolicyRepository overagePolicyRepository;

    @Mock
    private UsageOverageRepository usageOverageRepository;

    @Mock
    private UsageReconciliationLogRepository reconciliationLogRepository;

    @Mock
    private UsageAggregationService usageAggregationService;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private QuotaPolicyRepository quotaPolicyRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private InvoiceOrchestrationService invoiceOrchestrationService;

    @Mock
    private Authentication authentication;

    private UsageRolloverServiceImpl usageRolloverService;
    private OverageCalculationServiceImpl overageCalculationService;
    private UsagePeriodSummaryServiceImpl periodSummaryService;
    private UsageReconciliationServiceImpl reconciliationService;

    private BillingAccountEntity testAccount;
    private SubscriptionEntity testSubscription;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;

    @BeforeEach
    void setUp() {
        usageRolloverService = new UsageRolloverServiceImpl(
                usageRolloverRepository,
                overagePolicyRepository,
                subscriptionRepository
        );

        overageCalculationService = new OverageCalculationServiceImpl(
                usageOverageRepository,
                overagePolicyRepository,
                subscriptionRepository,
                periodSummaryRepository,
                invoiceOrchestrationService
        );

        periodSummaryService = new UsagePeriodSummaryServiceImpl(
                periodSummaryRepository,
                usageRolloverService,
                overageCalculationService,
                usageAggregationService,
                reconciliationLogRepository,
                subscriptionRepository,
                billingAccountRepository,
                quotaPolicyRepository,
                billingOwnershipGuard
        );

        reconciliationService = new UsageReconciliationServiceImpl(
                reconciliationLogRepository,
                periodSummaryRepository,
                usageAggregationService,
                periodSummaryService
        );

        periodStart = LocalDateTime.of(2026, 10, 1, 0, 0, 0);
        periodEnd = LocalDateTime.of(2026, 11, 1, 0, 0, 0);

        testAccount = BillingAccountEntity.builder()
                .id(100L)
                .companyId(500L)
                .build();

        testSubscription = SubscriptionEntity.builder()
                .id(10L)
                .billingAccountId(100L)
                .companyId(500L)
                .planId(1L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPeriodStart(periodStart)
                .currentPeriodEnd(periodEnd)
                .build();

        when(billingAccountRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(testAccount));
        when(subscriptionRepository.findActiveByBillingAccountId(100L)).thenReturn(Optional.of(testSubscription));
        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(testSubscription));
    }

    @Nested
    @DisplayName("Usage Aggregation & Period Calculation Tests")
    class AggregationAndPeriodTests {

        @Test
        @DisplayName("Scenario A: Creates OPEN period summary with authoritative aggregated usage from Module 28")
        void testCreateOpenPeriodSummary() {
            when(usageAggregationService.getAggregateUsage(100L, "resume_parses", periodStart, periodEnd))
                    .thenReturn(BigDecimal.valueOf(15.0000));

            QuotaPolicyEntity quotaPolicy = QuotaPolicyEntity.builder()
                    .metricKey("resume_parses")
                    .limitQuantity(BigDecimal.valueOf(50.0000))
                    .build();
            when(quotaPolicyRepository.findAccountOverride(100L, "resume_parses")).thenReturn(Optional.of(quotaPolicy));

            when(periodSummaryRepository.findByBillingAccountIdAndMetricKeyAndPeriodStartAndPeriodEnd(
                    100L, "resume_parses", periodStart, periodEnd
            )).thenReturn(Optional.empty());

            when(periodSummaryRepository.save(any(UsagePeriodSummaryEntity.class)))
                    .thenAnswer(inv -> {
                        UsagePeriodSummaryEntity e = inv.getArgument(0);
                        e.setId(1L);
                        return e;
                    });

            UsagePeriodSummaryDto result = periodSummaryService.getOrCreateCurrentPeriodSummary(100L, "resume_parses");

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(PeriodSummaryStatus.OPEN);
            assertThat(result.getNetUsageQuantity()).isEqualByComparingTo("15.0000");
            assertThat(result.getIncludedAllowance()).isEqualByComparingTo("50.0000");
            assertThat(result.getUnusedAllowance()).isEqualByComparingTo("35.0000"); // 50 - 15 = 35
            assertThat(result.getOverageQuantity()).isEqualByComparingTo("0.0000");
        }
    }

    @Nested
    @DisplayName("Non-Destructive Reset & Period Close Tests")
    class ResetAndPeriodCloseTests {

        @Test
        @DisplayName("Scenario B: Period close updates status to CLOSED, evaluates rollover and overage, initializes new OPEN period")
        void testPeriodCloseNonDestructive() {
            when(usageAggregationService.getAggregateUsage(100L, "resume_parses", periodStart, periodEnd))
                    .thenReturn(BigDecimal.valueOf(20.0000));

            QuotaPolicyEntity quotaPolicy = QuotaPolicyEntity.builder()
                    .metricKey("resume_parses")
                    .limitQuantity(BigDecimal.valueOf(50.0000))
                    .build();
            when(quotaPolicyRepository.findAccountOverride(100L, "resume_parses")).thenReturn(Optional.of(quotaPolicy));

            UsagePeriodSummaryEntity existingSummary = UsagePeriodSummaryEntity.builder()
                    .id(1L)
                    .billingAccountId(100L)
                    .subscriptionId(10L)
                    .metricKey("resume_parses")
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .status(PeriodSummaryStatus.OPEN)
                    .build();

            when(periodSummaryRepository.findByBillingAccountIdAndMetricKeyAndPeriodStartAndPeriodEnd(
                    100L, "resume_parses", periodStart, periodEnd
            )).thenReturn(Optional.of(existingSummary));

            when(periodSummaryRepository.save(any(UsagePeriodSummaryEntity.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            UsagePeriodSummaryDto closed = periodSummaryService.closePeriod(PeriodCloseRequest.builder()
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .idempotencyKey("close-key-001")
                    .build(), "admin@hyrrapp.com");

            assertThat(closed).isNotNull();
            assertThat(closed.getStatus()).isEqualTo(PeriodSummaryStatus.CLOSED);
            assertThat(closed.getClosedBy()).isEqualTo("admin@hyrrapp.com");
            assertThat(closed.getUnusedAllowance()).isEqualByComparingTo("30.0000"); // 50 - 20 = 30
        }

        @Test
        @DisplayName("Scenario C: Idempotent period close replay returns existing closed summary without duplicating actions")
        void testIdempotentPeriodCloseReplay() {
            UsagePeriodSummaryEntity alreadyClosed = UsagePeriodSummaryEntity.builder()
                    .id(1L)
                    .billingAccountId(100L)
                    .subscriptionId(10L)
                    .metricKey("resume_parses")
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .status(PeriodSummaryStatus.CLOSED)
                    .netUsageQuantity(BigDecimal.valueOf(20.0000))
                    .closedBy("admin@hyrrapp.com")
                    .build();

            when(periodSummaryRepository.findByBillingAccountIdAndMetricKeyAndPeriodStartAndPeriodEnd(
                    100L, "resume_parses", periodStart, periodEnd
            )).thenReturn(Optional.of(alreadyClosed));

            UsagePeriodSummaryDto replay = periodSummaryService.closePeriod(PeriodCloseRequest.builder()
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .idempotencyKey("close-key-001")
                    .build(), "admin@hyrrapp.com");

            assertThat(replay).isNotNull();
            assertThat(replay.getStatus()).isEqualTo(PeriodSummaryStatus.CLOSED);
            verify(periodSummaryRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Rollover Policy & Ledger Tests")
    class RolloverPolicyTests {

        @Test
        @DisplayName("Scenario D: Calculates rollover capped at maxRolloverQuantity and records in ledger")
        void testRolloverCalculationWithCap() {
            // Unused = 30, policy cap = 15 -> should grant exactly 15
            UsagePeriodSummaryEntity closedSummary = UsagePeriodSummaryEntity.builder()
                    .id(1L)
                    .billingAccountId(100L)
                    .subscriptionId(10L)
                    .metricKey("resume_parses")
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .unusedAllowance(BigDecimal.valueOf(30.0000))
                    .status(PeriodSummaryStatus.CLOSED)
                    .build();

            OveragePolicyEntity policy = OveragePolicyEntity.builder()
                    .metricKey("resume_parses")
                    .rolloverEnabled(true)
                    .maxRolloverQuantity(BigDecimal.valueOf(15.0000))
                    .rolloverExpiryPeriods(2)
                    .build();

            when(overagePolicyRepository.findAccountOverride(100L, "resume_parses")).thenReturn(Optional.of(policy));
            when(usageRolloverRepository.findByBillingAccountIdAndMetricKeyAndSourcePeriodStartAndSourcePeriodEnd(
                    eq(100L), eq("resume_parses"), eq(periodStart), eq(periodEnd)
            )).thenReturn(Optional.empty());

            when(usageRolloverRepository.save(any(UsageRolloverEntity.class)))
                    .thenAnswer(inv -> {
                        UsageRolloverEntity r = inv.getArgument(0);
                        r.setId(77L);
                        return r;
                    });

            UsageRolloverDto rollover = usageRolloverService.calculateAndApplyRollover(
                    closedSummary, periodEnd, periodEnd.plusMonths(1)
            );

            assertThat(rollover).isNotNull();
            assertThat(rollover.getRolloverQuantityGranted()).isEqualByComparingTo("15.0000"); // Capped at 15!
            assertThat(rollover.getStatus()).isEqualTo(RolloverStatus.ACTIVE);
            assertThat(rollover.getRemainingQuantity()).isEqualByComparingTo("15.0000");
        }

        @Test
        @DisplayName("Scenario E: Stale rollovers are transitioned to EXPIRED status")
        void testExpireStaleRollovers() {
            LocalDateTime now = LocalDateTime.now();
            UsageRolloverEntity stale = UsageRolloverEntity.builder()
                    .id(99L)
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .rolloverQuantityGranted(BigDecimal.valueOf(10.0000))
                    .rolloverQuantityConsumed(BigDecimal.valueOf(2.0000))
                    .status(RolloverStatus.ACTIVE)
                    .expiresAt(now.minusDays(1))
                    .build();

            when(usageRolloverRepository.findExpiredActiveRollovers(any())).thenReturn(Collections.singletonList(stale));

            int count = usageRolloverService.expireStaleRollovers(now);

            assertThat(count).isEqualTo(1);
            assertThat(stale.getStatus()).isEqualTo(RolloverStatus.EXPIRED);
            assertThat(stale.getRolloverQuantityExpired()).isEqualByComparingTo("8.0000");
            verify(usageRolloverRepository).save(stale);
        }
    }

    @Nested
    @DisplayName("Overage Policy, Pricing & Invoicing Tests")
    class OveragePolicyTests {

        @Test
        @DisplayName("Scenario F: Calculates overage charge with unit price, rounding and approval requirement")
        void testOverageCalculationWithApproval() {
            UsagePeriodSummaryEntity closedSummary = UsagePeriodSummaryEntity.builder()
                    .id(1L)
                    .billingAccountId(100L)
                    .subscriptionId(10L)
                    .metricKey("resume_parses")
                    .overageQuantity(BigDecimal.valueOf(12.0000))
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .build();

            OveragePolicyEntity policy = OveragePolicyEntity.builder()
                    .metricKey("resume_parses")
                    .isOverageEnabled(true)
                    .unitPrice(BigDecimal.valueOf(2.5000))
                    .currency("INR")
                    .minBillableQuantity(BigDecimal.ONE)
                    .requiresAdminApproval(true) // Requires approval!
                    .build();

            when(overagePolicyRepository.findAccountOverride(100L, "resume_parses")).thenReturn(Optional.of(policy));
            when(usageOverageRepository.findByPeriodSummaryId(1L)).thenReturn(Optional.empty());

            when(usageOverageRepository.save(any(UsageOverageEntity.class)))
                    .thenAnswer(inv -> {
                        UsageOverageEntity o = inv.getArgument(0);
                        o.setId(501L);
                        return o;
                    });

            UsageOverageDto overage = overageCalculationService.calculateOverage(closedSummary);

            assertThat(overage).isNotNull();
            assertThat(overage.getOverageQuantity()).isEqualByComparingTo("12.0000");
            assertThat(overage.getTotalCharge()).isEqualByComparingTo("30.00"); // 12 * 2.5 = 30.00
            assertThat(overage.getStatus()).isEqualTo(OverageStatus.PENDING_APPROVAL); // Requires approval
        }

        @Test
        @DisplayName("Scenario G: Invoicing an approved overage calls Module 22 and updates status to INVOICED")
        void testInvoiceApprovedOverage() {
            UsageOverageEntity approved = UsageOverageEntity.builder()
                    .id(501L)
                    .periodSummaryId(1L)
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .overageQuantity(BigDecimal.valueOf(10.0000))
                    .billableQuantity(BigDecimal.valueOf(10.0000))
                    .unitPrice(BigDecimal.valueOf(2.5000))
                    .currency("INR")
                    .totalCharge(BigDecimal.valueOf(25.00))
                    .status(OverageStatus.APPROVED)
                    .build();

            when(usageOverageRepository.findById(501L)).thenReturn(Optional.of(approved));
            when(invoiceOrchestrationService.generateOrGetInvoice(any(InvoiceGenerationRequestDto.class), anyString()))
                    .thenReturn(InvoiceEntity.builder().id(999L).build());

            when(usageOverageRepository.save(any(UsageOverageEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            UsageOverageDto invoiced = overageCalculationService.invoiceOverage(501L, "admin@hyrrapp.com");

            assertThat(invoiced).isNotNull();
            assertThat(invoiced.getStatus()).isEqualTo(OverageStatus.INVOICED);
            assertThat(invoiced.getInvoiceId()).isEqualTo(999L);
            verify(invoiceOrchestrationService).generateOrGetInvoice(any(), eq("admin@hyrrapp.com"));
        }
    }

    @Nested
    @DisplayName("Late-Arriving Usage & Reconciliation Tests")
    class LateUsageAndReconciliationTests {

        @Test
        @DisplayName("Scenario H: Late usage on CLOSED period flags RECONCILIATION_REQUIRED and logs discrepancy")
        void testLateUsageDetection() {
            LocalDateTime eventTime = LocalDateTime.of(2026, 10, 15, 12, 0, 0); // Inside closed period!
            UsagePeriodSummaryEntity closedSummary = UsagePeriodSummaryEntity.builder()
                    .id(1L)
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .netUsageQuantity(BigDecimal.valueOf(20.0000))
                    .status(PeriodSummaryStatus.CLOSED)
                    .build();

            when(periodSummaryRepository.findPeriodForTimestamp(100L, "resume_parses", eventTime))
                    .thenReturn(Optional.of(closedSummary));

            periodSummaryService.notifyLateArrivingUsage(100L, "resume_parses", eventTime, BigDecimal.valueOf(3.0000));

            assertThat(closedSummary.getStatus()).isEqualTo(PeriodSummaryStatus.RECONCILIATION_REQUIRED);
            verify(periodSummaryRepository).save(closedSummary);
            verify(reconciliationLogRepository).save(any(UsageReconciliationLogEntity.class));
        }

        @Test
        @DisplayName("Scenario I: Preview recalculation detects live vs recorded usage delta")
        void testPreviewRecalculationDelta() {
            UsagePeriodSummaryEntity closedSummary = UsagePeriodSummaryEntity.builder()
                    .id(1L)
                    .billingAccountId(100L)
                    .metricKey("resume_parses")
                    .periodStart(periodStart)
                    .periodEnd(periodEnd)
                    .netUsageQuantity(BigDecimal.valueOf(20.0000))
                    .totalEffectiveAllowance(BigDecimal.valueOf(50.0000))
                    .status(PeriodSummaryStatus.RECONCILIATION_REQUIRED)
                    .build();

            when(periodSummaryRepository.findById(1L)).thenReturn(Optional.of(closedSummary));
            // Live usage has increased by 5 due to late-arriving events
            when(usageAggregationService.getAggregateUsage(100L, "resume_parses", periodStart, periodEnd))
                    .thenReturn(BigDecimal.valueOf(25.0000));

            PeriodRecalculationPreviewDto preview = periodSummaryService.previewRecalculation(1L);

            assertThat(preview).isNotNull();
            assertThat(preview.getDiscrepancyDetected()).isTrue();
            assertThat(preview.getUsageDelta()).isEqualByComparingTo("5.0000"); // 25 - 20 = 5
            assertThat(preview.getCurrentNetUsage()).isEqualByComparingTo("20.0000");
            assertThat(preview.getRecalculatedNetUsage()).isEqualByComparingTo("25.0000");
        }
    }

    @Nested
    @DisplayName("Security & Tenant Isolation Tests")
    class SecurityAndTenantIsolationTests {

        @Test
        @DisplayName("Scenario J: Unauthorized customer cannot access another tenant's usage history (IDOR defense)")
        void testTenantAccessViolation() {
            doThrow(new TenantAccessViolationException("Access denied"))
                    .when(billingOwnershipGuard).assertCanAccessBillingAccount(authentication, 999L);

            CustomerUsagePeriodController controller = new CustomerUsagePeriodController(
                    periodSummaryService,
                    usageRolloverService,
                    overageCalculationService,
                    billingAccountRepository,
                    billingOwnershipGuard
            );

            assertThatThrownBy(() -> controller.getUsageSummary(999L, null, authentication))
                    .isInstanceOf(TenantAccessViolationException.class);
        }
    }
}
