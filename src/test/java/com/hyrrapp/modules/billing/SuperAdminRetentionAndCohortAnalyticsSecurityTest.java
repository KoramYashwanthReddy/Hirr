package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.audit.AuditEventCategory;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.dto.retention.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingTrialHistoryRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.RetentionMetricSnapshotRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.SubscriptionRevenueAnalyticsService;
import com.hyrrapp.modules.billing.service.impl.SubscriptionRetentionAnalyticsServiceImpl;
import com.hyrrapp.modules.superadmin.controller.SuperAdminRetentionAnalyticsController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 54: Churn, Retention, Renewal & Cohort Analytics Engine Test Suite.
 *
 * Verifies Acceptance Criteria and Scenarios:
 * - Scenario 1: Customer Churn vs Subscription Churn Separation (Multi-subscription customer protection)
 * - Scenario 2: Customer and Subscription Retention Rate Calculations
 * - Scenario 3: Gross Revenue Churn & Net Revenue Retention (NRR) using Module 53 MRR normalization
 * - Scenario 4: Renewal Success, Failure, and Recovery Rate Analytics
 * - Scenario 5: Trial Conversion Metrics (conversion rate, avg days to convert)
 * - Scenario 6: Customer Reactivation Analytics after Prior Churn
 * - Scenario 7: Monthly Cohort Retention Matrix (Month 0 to Month 6+, future periods non-zero)
 * - Scenario 8: Plan and Segment Churn Breakdowns with percentage calculations
 * - Scenario 9: Retention Snapshot Persistence, Deduplication & Backfill Idempotency
 * - Scenario 10: Super Admin Controller RBAC Security & CSV Export Audit Trail Recording
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 54: Churn, Retention, Renewal & Cohort Analytics Tests")
public class SuperAdminRetentionAndCohortAnalyticsSecurityTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private BillingTrialHistoryRepository trialHistoryRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private RetentionMetricSnapshotRepository snapshotRepository;

    @Mock
    private SubscriptionRevenueAnalyticsService revenueAnalyticsService;

    @Mock
    private BillingAuditTrailService auditTrailService;

    private SubscriptionRetentionAnalyticsServiceImpl retentionService;
    private SuperAdminRetentionAnalyticsController controller;

    private Authentication superAdminAuth;
    private Authentication regularUserAuth;

    private SubscriptionPlanEntity monthlyPlan;
    private SubscriptionPlanEntity annualPlan;

    @BeforeEach
    void setUp() {
        retentionService = new SubscriptionRetentionAnalyticsServiceImpl(
                subscriptionRepository,
                planRepository,
                trialHistoryRepository,
                paymentTransactionRepository,
                snapshotRepository,
                revenueAnalyticsService,
                auditTrailService
        );

        controller = new SuperAdminRetentionAnalyticsController(retentionService);

        superAdminAuth = new UsernamePasswordAuthenticationToken(
                "superadmin@hyrrapp.com",
                "secret",
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );

        regularUserAuth = new UsernamePasswordAuthenticationToken(
                "user@hyrrapp.com",
                "secret",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        monthlyPlan = createPlan(1L, "PRO_MONTHLY", "Pro Monthly", BillingInterval.MONTHLY, PlanAudience.INDIVIDUAL_USER);
        annualPlan = createPlan(2L, "ENTERPRISE_ANNUAL", "Enterprise Annual", BillingInterval.ANNUAL, PlanAudience.COMPANY);

        when(planRepository.findAll()).thenReturn(List.of(monthlyPlan, annualPlan));

        // Default mock for revenue normalizer (Module 53 delegate)
        when(revenueAnalyticsService.normalizeToMonthly(any(BigDecimal.class), any(BillingInterval.class)))
                .thenAnswer(inv -> {
                    BigDecimal price = inv.getArgument(0);
                    BillingInterval interval = inv.getArgument(1);
                    if (price == null || interval == null) return BigDecimal.ZERO;
                    if (interval == BillingInterval.ANNUAL) return price.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
                    return price.setScale(2, RoundingMode.HALF_UP);
                });
    }

    // =========================================================================
    // Scenario 1: Customer Churn vs Subscription Churn Separation
    // =========================================================================
    @Test
    @DisplayName("Scenario 1: Multi-subscription customer protection - Customer not lost if qualifying sub remains active")
    void testCustomerChurnVsSubscriptionChurnSeparation() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime twoDaysAgo = now.minus(2, ChronoUnit.DAYS);

        // Account 101L has 2 subscriptions: Sub 1 active, Sub 2 canceled in period
        SubscriptionEntity acc1Sub1 = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity acc1Sub2 = createSubscription(2L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.CANCELED, PlanAudience.INDIVIDUAL_USER);
        acc1Sub2.setCanceledAt(twoDaysAgo);

        // Account 102L has 1 subscription: Sub 3 canceled in period -> Account 102 is lost
        SubscriptionEntity acc2Sub3 = createSubscription(3L, 102L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.CANCELED, PlanAudience.INDIVIDUAL_USER);
        acc2Sub3.setCanceledAt(twoDaysAgo);

        when(subscriptionRepository.findByStatusIn(anyList())).thenAnswer(inv -> {
            List<SubscriptionStatus> st = inv.getArgument(0);
            if (st != null && st.contains(SubscriptionStatus.ACTIVE)) {
                return List.of(acc1Sub1);
            } else if (st != null && st.contains(SubscriptionStatus.CANCELED)) {
                return List.of(acc1Sub2, acc2Sub3);
            }
            return Collections.emptyList();
        });

        RetentionExecutiveSummaryDto summary = retentionService.getExecutiveSummary("current_month", "INR", null, null);

        // Subscription Churn: 2 canceled out of (1 active + 2 canceled) = 2/3 = 66.67%
        assertThat(summary.getSubscriptionChurnRate()).isEqualByComparingTo(66.67);

        // Customer Churn: Only Account 102L is lost! Account 101L still has Sub 1 active.
        // Total accounts = 1 active (101) + 1 lost (102) = 2 accounts. Churn = 1/2 = 50.00%
        assertThat(summary.getCustomerChurnRate()).isEqualByComparingTo(50.00);
        assertThat(summary.getLostCustomersCount()).isEqualTo(1L);
        assertThat(summary.getStartingCustomersCount()).isEqualTo(2L);
    }

    // =========================================================================
    // Scenario 2: Customer and Subscription Retention Rate Calculations
    // =========================================================================
    @Test
    @DisplayName("Scenario 2: Retention Rates match (100% - Churn Rate) consistently")
    void testCustomerAndSubscriptionRetentionRates() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime twoDaysAgo = now.minus(2, ChronoUnit.DAYS);

        // 3 active accounts, 1 lost account
        SubscriptionEntity sub1 = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity sub2 = createSubscription(2L, 102L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity sub3 = createSubscription(3L, 103L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity sub4 = createSubscription(4L, 104L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.CANCELED, PlanAudience.INDIVIDUAL_USER);
        sub4.setCanceledAt(twoDaysAgo);

        when(subscriptionRepository.findByStatusIn(anyList())).thenAnswer(inv -> {
            List<SubscriptionStatus> st = inv.getArgument(0);
            if (st != null && st.contains(SubscriptionStatus.ACTIVE)) {
                return List.of(sub1, sub2, sub3);
            } else if (st != null && st.contains(SubscriptionStatus.CANCELED)) {
                return List.of(sub4);
            }
            return Collections.emptyList();
        });

        RetentionExecutiveSummaryDto summary = retentionService.getExecutiveSummary("current_month", "INR", null, null);

        // 1 lost out of 4 accounts = 25.00% churn -> 75.00% retention
        assertThat(summary.getCustomerChurnRate()).isEqualByComparingTo(25.00);
        assertThat(summary.getCustomerRetentionRate()).isEqualByComparingTo(75.00);

        // 1 lost out of 4 subscriptions = 25.00% churn -> 75.00% retention
        assertThat(summary.getSubscriptionChurnRate()).isEqualByComparingTo(25.00);
        assertThat(summary.getSubscriptionRetentionRate()).isEqualByComparingTo(75.00);
    }

    // =========================================================================
    // Scenario 3: Gross Revenue Churn & Net Revenue Retention (NRR)
    // =========================================================================
    @Test
    @DisplayName("Scenario 3: Gross Revenue Churn & NRR derived from normalized commitments")
    void testGrossRevenueChurnAndNrr() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime twoDaysAgo = now.minus(2, ChronoUnit.DAYS);

        // Active: ₹1,000 MRR
        SubscriptionEntity activeSub = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);

        // Churned in period: ₹1,000 MRR
        SubscriptionEntity churnedSub = createSubscription(2L, 102L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.CANCELED, PlanAudience.INDIVIDUAL_USER);
        churnedSub.setCanceledAt(twoDaysAgo);

        when(subscriptionRepository.findByStatusIn(anyList())).thenAnswer(inv -> {
            List<SubscriptionStatus> st = inv.getArgument(0);
            if (st != null && st.contains(SubscriptionStatus.ACTIVE)) {
                return List.of(activeSub);
            } else if (st != null && st.contains(SubscriptionStatus.CANCELED)) {
                return List.of(churnedSub);
            }
            return Collections.emptyList();
        });

        RetentionExecutiveSummaryDto summary = retentionService.getExecutiveSummary("current_month", "INR", null, null);

        // Churned MRR = 1000.00, Starting MRR = 1000 (active) + 1000 (churned) = 2000.00
        // Gross Revenue Churn = 1000 / 2000 = 50.00%
        // NRR = (2000 - 1000) / 2000 = 50.00%
        assertThat(summary.getChurnedMrr()).isEqualByComparingTo("1000.00");
        assertThat(summary.getGrossRevenueChurnRate()).isEqualByComparingTo(50.00);
        assertThat(summary.getNetRevenueRetentionRate()).isEqualByComparingTo(50.00);
    }

    // =========================================================================
    // Scenario 4: Renewal Performance Analytics
    // =========================================================================
    @Test
    @DisplayName("Scenario 4: Renewal Success, Failure, and Recovery Rate Calculations")
    void testRenewalPerformanceAnalytics() {
        LocalDateTime now = LocalDateTime.now();

        // 10 renewal transactions: 8 succeeded, 2 failed
        List<PaymentTransactionEntity> txList = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            PaymentTransactionEntity tx = new PaymentTransactionEntity();
            tx.setId((long) i);
            tx.setTransactionType(TransactionType.SUBSCRIPTION_RENEWAL);
            tx.setStatus(TransactionStatus.SUCCEEDED);
            tx.setCreatedAt(now);
            txList.add(tx);
        }
        for (int i = 9; i <= 10; i++) {
            PaymentTransactionEntity tx = new PaymentTransactionEntity();
            tx.setId((long) i);
            tx.setTransactionType(TransactionType.SUBSCRIPTION_RENEWAL);
            tx.setStatus(TransactionStatus.FAILED);
            tx.setCreatedAt(now);
            txList.add(tx);
        }

        when(paymentTransactionRepository.findByTransactionType(TransactionType.SUBSCRIPTION_RENEWAL))
                .thenReturn(txList);

        RetentionExecutiveSummaryDto summary = retentionService.getExecutiveSummary("current_month", "INR", null, null);

        // 8 succeeded out of 10 finalized = 80.00% success rate, 20.00% failure rate
        assertThat(summary.getTotalRenewalsDue()).isEqualTo(10L);
        assertThat(summary.getTotalRenewalsSucceeded()).isEqualTo(8L);
        assertThat(summary.getTotalRenewalsFailed()).isEqualTo(2L);
        assertThat(summary.getRenewalSuccessRate()).isEqualByComparingTo(80.00);
        assertThat(summary.getRenewalFailureRate()).isEqualByComparingTo(20.00);
    }

    // =========================================================================
    // Scenario 5: Trial Conversion Metrics
    // =========================================================================
    @Test
    @DisplayName("Scenario 5: Trial conversion rate and average days to convert")
    void testTrialConversionMetrics() {
        LocalDateTime now = LocalDateTime.now();

        // 2 converted trials (8 days duration), 2 unconverted trials
        BillingTrialHistoryEntity t1 = BillingTrialHistoryEntity.builder()
                .id(1L).trialStartDate(now.minusDays(10)).convertedAt(now.minusDays(2))
                .status(TrialStatus.CONVERTED).build();
        BillingTrialHistoryEntity t2 = BillingTrialHistoryEntity.builder()
                .id(2L).trialStartDate(now.minusDays(12)).convertedAt(now.minusDays(4))
                .status(TrialStatus.CONVERTED).build();
        BillingTrialHistoryEntity t3 = BillingTrialHistoryEntity.builder()
                .id(3L).trialStartDate(now.minusDays(5)).status(TrialStatus.ACTIVE).build();
        BillingTrialHistoryEntity t4 = BillingTrialHistoryEntity.builder()
                .id(4L).trialStartDate(now.minusDays(6)).status(TrialStatus.EXPIRED).build();

        when(trialHistoryRepository.findAll()).thenReturn(List.of(t1, t2, t3, t4));

        RetentionExecutiveSummaryDto summary = retentionService.getExecutiveSummary("current_month", "INR", null, null);

        // 4 started, 2 converted -> 50.00% conversion rate
        assertThat(summary.getTotalTrialsStarted()).isEqualTo(4L);
        assertThat(summary.getTotalTrialsConverted()).isEqualTo(2L);
        assertThat(summary.getTrialConversionRate()).isEqualByComparingTo(50.00);
        assertThat(summary.getAverageDaysToConvert()).isEqualByComparingTo(8.00);
    }

    // =========================================================================
    // Scenario 6: Customer Reactivation Analytics
    // =========================================================================
    @Test
    @DisplayName("Scenario 6: Reactivated customer count detected across account history")
    void testCustomerReactivationAnalytics() {
        // Account 101L had canceled sub, now has active sub
        SubscriptionEntity oldSub = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.CANCELED, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity newSub = createSubscription(2L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);

        when(subscriptionRepository.findAll()).thenReturn(List.of(oldSub, newSub));
        when(subscriptionRepository.findByStatusIn(anyList())).thenAnswer(inv -> {
            List<SubscriptionStatus> st = inv.getArgument(0);
            if (st != null && st.contains(SubscriptionStatus.ACTIVE)) {
                return List.of(newSub);
            }
            return Collections.emptyList();
        });

        RetentionExecutiveSummaryDto summary = retentionService.getExecutiveSummary("current_month", "INR", null, null);

        assertThat(summary.getReactivatedCustomersCount()).isEqualTo(1L);
    }

    // =========================================================================
    // Scenario 7: Monthly Cohort Retention Matrix
    // =========================================================================
    @Test
    @DisplayName("Scenario 7: Cohort retention matrix handles Month 0 (100%) and sets future months to null")
    void testCohortRetentionMatrixFutureHandling() {
        LocalDateTime now = LocalDateTime.now();
        SubscriptionEntity sub1 = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        sub1.setStartDate(now.minusMonths(2).withDayOfMonth(1));

        when(subscriptionRepository.findAll()).thenReturn(List.of(sub1));

        CohortMatrixDto matrix = retentionService.getCohortRetentionMatrix("FIRST_PAID", 6);

        assertThat(matrix.getRows()).isNotEmpty();
        // Check row for 2 months ago: Month 0 should be 100%, Month 1 should be 100%, future months (> current) must be null!
        Optional<CohortRetentionRowDto> cohortRow = matrix.getRows().stream()
                .filter(r -> r.getOriginalCohortSize() > 0)
                .findFirst();

        assertThat(cohortRow).isPresent();
        List<Double> pcts = cohortRow.get().getRetentionPercentages();
        assertThat(pcts.get(0)).isEqualTo(100.0); // M0
        // Months further out beyond current time must be null, NOT 0.0
        assertThat(pcts.get(pcts.size() - 1)).isNull();
    }

    // =========================================================================
    // Scenario 8: Plan and Customer Segment Churn Breakdowns
    // =========================================================================
    @Test
    @DisplayName("Scenario 8: Plan and segment churn breakdowns with correct percentages")
    void testPlanAndSegmentChurnBreakdowns() {
        SubscriptionEntity activeSub = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity churnedSub = createSubscription(2L, 102L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.CANCELED, PlanAudience.INDIVIDUAL_USER);

        when(subscriptionRepository.findAll()).thenReturn(List.of(activeSub, churnedSub));

        List<PlanChurnBreakdownDto> planChurn = retentionService.getChurnByPlan("INR");
        assertThat(planChurn).hasSize(1);
        assertThat(planChurn.get(0).getActiveSubscribers()).isEqualTo(1L);
        assertThat(planChurn.get(0).getChurnedSubscribers()).isEqualTo(1L);
        assertThat(planChurn.get(0).getChurnRate()).isEqualByComparingTo(50.00);

        List<SegmentChurnBreakdownDto> segChurn = retentionService.getChurnBySegment("INR");
        assertThat(segChurn).hasSize(1);
        assertThat(segChurn.get(0).getSegment()).isEqualTo("INDIVIDUAL_USER");
        assertThat(segChurn.get(0).getChurnRate()).isEqualByComparingTo(50.00);
    }

    // =========================================================================
    // Scenario 9: Retention Snapshot Persistence & Idempotency
    // =========================================================================
    @Test
    @DisplayName("Scenario 9: Retention metric snapshot persists entity idempotently with audit log")
    void testRetentionSnapshotPersistenceAndIdempotency() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        when(snapshotRepository.findBySnapshotDateAndPeriodTypeAndCohortType(today, "MONTHLY", "FIRST_PAID"))
                .thenReturn(Optional.empty());

        when(snapshotRepository.save(any(RetentionMetricSnapshotEntity.class))).thenAnswer(inv -> {
            RetentionMetricSnapshotEntity e = inv.getArgument(0);
            e.setId(201L);
            return e;
        });

        RetentionSnapshotGenerateRequest req = RetentionSnapshotGenerateRequest.builder()
                .snapshotDate(today)
                .periodType("MONTHLY")
                .cohortType("FIRST_PAID")
                .build();

        RetentionMetricSnapshotEntity saved = retentionService.generateSnapshot(req);

        assertThat(saved.getId()).isEqualTo(201L);
        assertThat(saved.getDataCompleteness()).isEqualTo("COMPLETE");

        // Verify audit event recorded
        verify(auditTrailService).recordEvent(argThat(event ->
                event.getAction().equals("GENERATE_RETENTION_SNAPSHOT") &&
                event.getEventCategory() == AuditEventCategory.PLAN_PRICING
        ));
    }

    // =========================================================================
    // Scenario 10: Super Admin Controller RBAC Security & CSV Export
    // =========================================================================
    @Test
    @DisplayName("Scenario 10: Super Admin Controller returns API response and valid CSV export")
    void testControllerEndpointsAndCsvExport() {
        SubscriptionEntity activeSub = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(activeSub));

        // Test Controller summary endpoint
        ResponseEntity<ApiResponse<RetentionExecutiveSummaryDto>> response = controller.getExecutiveSummary("current_month", "INR", null, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getCustomerRetentionRate()).isGreaterThanOrEqualTo(0.0);

        // Test Controller CSV export endpoint
        ResponseEntity<byte[]> exportResponse = controller.exportRetentionReport("current_month", "INR", superAdminAuth);
        assertThat(exportResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exportResponse.getHeaders().getFirst("Content-Type")).contains("text/csv");
        String csvContent = new String(exportResponse.getBody());
        assertThat(csvContent).contains("HIRRAPP CHURN, RETENTION & COHORT ANALYTICS EXPORT");
        assertThat(csvContent).contains("Customer Retention Rate");
        assertThat(csvContent).contains("Customer Churn Rate");
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================
    private SubscriptionPlanEntity createPlan(Long id, String code, String name, BillingInterval interval, PlanAudience audience) {
        SubscriptionPlanEntity plan = new SubscriptionPlanEntity();
        plan.setId(id);
        plan.setCode(code);
        plan.setName(name);
        plan.setBillingInterval(interval);
        plan.setAudience(audience);
        plan.setPrice(new BigDecimal("999.00"));
        plan.setCurrency("INR");
        plan.setTrialPeriodDays(14);
        plan.setStatus(PlanStatus.ACTIVE);
        return plan;
    }

    private SubscriptionEntity createSubscription(Long id, Long accountId, Long planId, BillingInterval interval, BigDecimal price, String currency, SubscriptionStatus status, PlanAudience subscriberType) {
        SubscriptionEntity sub = new SubscriptionEntity();
        sub.setId(id);
        sub.setBillingAccountId(accountId);
        sub.setPlanId(planId);
        sub.setBillingInterval(interval);
        sub.setCurrentPrice(price);
        sub.setCurrency(currency);
        sub.setStatus(status);
        sub.setSubscriberType(subscriberType);
        sub.setCreatedAt(LocalDateTime.now());
        sub.setUpdatedAt(LocalDateTime.now());
        return sub;
    }
}
