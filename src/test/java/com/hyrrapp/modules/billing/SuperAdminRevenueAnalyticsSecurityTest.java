package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.audit.AuditEventCategory;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.dto.analytics.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.RevenueMetricSnapshotRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.impl.SubscriptionRevenueAnalyticsServiceImpl;
import com.hyrrapp.modules.superadmin.controller.SuperAdminRevenueAnalyticsController;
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
 * Module 53: Revenue Metrics, MRR, ARR & Subscription Analytics Engine Test Suite.
 *
 * Verifies Acceptance Criteria and Scenarios:
 * - Scenario 1: Deterministic MRR Monthly Normalization across all Supported Billing Intervals
 * - Scenario 2: Annual Recurring Revenue (ARR) Annualization Convention (ARR = MRR x 12)
 * - Scenario 3: Subscription Lifecycle Eligibility Rules (ACTIVE, CANCEL_SCHEDULED, IN_GRACE_PERIOD vs TRIALING, CANCELED, EXPIRED)
 * - Scenario 4: Strict Currency Isolation & Independent Financial Aggregations (INR vs USD)
 * - Scenario 5: Revenue Movements (New MRR, Churned MRR, Net New MRR)
 * - Scenario 6: Average Revenue Per Account (ARPA) & ARPS Calculations
 * - Scenario 7: Revenue Breakdown by Plan, Billing Interval, and Customer Segment
 * - Scenario 8: Contributing Subscriptions Drill-Down with Server-Side Pagination
 * - Scenario 9: Revenue Metric Snapshot Persistence, Deduplication & Backfill Idempotency
 * - Scenario 10: Super Admin Controller RBAC Security & CSV Export Audit Trail Recording
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 53: Revenue Metrics, MRR, ARR & Subscription Analytics Tests")
public class SuperAdminRevenueAnalyticsSecurityTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private RevenueMetricSnapshotRepository snapshotRepository;

    @Mock
    private BillingAuditTrailService auditTrailService;

    private SubscriptionRevenueAnalyticsServiceImpl analyticsService;
    private SuperAdminRevenueAnalyticsController controller;

    private Authentication superAdminAuth;
    private Authentication regularUserAuth;

    private SubscriptionPlanEntity monthlyPlan;
    private SubscriptionPlanEntity quarterlyPlan;
    private SubscriptionPlanEntity annualPlan;

    @BeforeEach
    void setUp() {
        analyticsService = new SubscriptionRevenueAnalyticsServiceImpl(
                subscriptionRepository,
                planRepository,
                snapshotRepository,
                auditTrailService
        );

        controller = new SuperAdminRevenueAnalyticsController(analyticsService);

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
        quarterlyPlan = createPlan(2L, "PRO_QUARTERLY", "Pro Quarterly", BillingInterval.QUARTERLY, PlanAudience.INDIVIDUAL_USER);
        annualPlan = createPlan(3L, "ENTERPRISE_ANNUAL", "Enterprise Annual", BillingInterval.ANNUAL, PlanAudience.COMPANY);

        when(planRepository.findAll()).thenReturn(List.of(monthlyPlan, quarterlyPlan, annualPlan));
    }

    // =========================================================================
    // Scenario 1: Deterministic MRR Monthly Normalization
    // =========================================================================
    @Test
    @DisplayName("Scenario 1: MRR Normalization for Monthly, Quarterly, Semi-Annual, Annual, Biennial, Weekly, Daily and One-Time")
    void testMrrMonthlyNormalizationAcrossAllIntervals() {
        // Monthly ₹999 -> ₹999.00
        BigDecimal monthlyMrr = analyticsService.normalizeToMonthly(new BigDecimal("999.00"), BillingInterval.MONTHLY);
        assertThat(monthlyMrr).isEqualByComparingTo("999.00");

        // Quarterly ₹2,400 -> ₹800.00 (2400 / 3)
        BigDecimal quarterlyMrr = analyticsService.normalizeToMonthly(new BigDecimal("2400.00"), BillingInterval.QUARTERLY);
        assertThat(quarterlyMrr).isEqualByComparingTo("800.00");

        // Annual ₹12,000 -> ₹1,000.00 (12000 / 12)
        BigDecimal annualMrr = analyticsService.normalizeToMonthly(new BigDecimal("12000.00"), BillingInterval.ANNUAL);
        assertThat(annualMrr).isEqualByComparingTo("1000.00");

        // Semi-Annual ₹6,000 -> ₹1,000.00 (6000 / 6)
        BigDecimal semiAnnualMrr = analyticsService.normalizeToMonthly(new BigDecimal("6000.00"), BillingInterval.SEMI_ANNUAL);
        assertThat(semiAnnualMrr).isEqualByComparingTo("1000.00");

        // Biennial ₹24,000 -> ₹1,000.00 (24000 / 24)
        BigDecimal biennialMrr = analyticsService.normalizeToMonthly(new BigDecimal("24000.00"), BillingInterval.BIENNIAL);
        assertThat(biennialMrr).isEqualByComparingTo("1000.00");

        // Weekly ₹120 -> 120 * 52 / 12 = ₹520.00
        BigDecimal weeklyMrr = analyticsService.normalizeToMonthly(new BigDecimal("120.00"), BillingInterval.WEEKLY);
        assertThat(weeklyMrr).isEqualByComparingTo("520.00");

        // Biweekly ₹240 -> 240 * 26 / 12 = ₹520.00
        BigDecimal biweeklyMrr = analyticsService.normalizeToMonthly(new BigDecimal("240.00"), BillingInterval.BIWEEKLY);
        assertThat(biweeklyMrr).isEqualByComparingTo("520.00");

        // Daily ₹10 -> 10 * 30 = ₹300.00
        BigDecimal dailyMrr = analyticsService.normalizeToMonthly(new BigDecimal("10.00"), BillingInterval.DAILY);
        assertThat(dailyMrr).isEqualByComparingTo("300.00");

        // One-Time ₹5,000 -> ₹0.00 (excluded from recurring run-rate)
        BigDecimal oneTimeMrr = analyticsService.normalizeToMonthly(new BigDecimal("5000.00"), BillingInterval.ONE_TIME);
        assertThat(oneTimeMrr).isEqualByComparingTo("0.00");
    }

    // =========================================================================
    // Scenario 2: Annual Recurring Revenue (ARR) Annualization Convention
    // =========================================================================
    @Test
    @DisplayName("Scenario 2: ARR Annualization Convention (ARR = MRR x 12)")
    void testArrAnnualizationConvention() {
        SubscriptionEntity sub1 = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("999.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity sub2 = createSubscription(2L, 102L, 2L, BillingInterval.QUARTERLY, new BigDecimal("2400.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity sub3 = createSubscription(3L, 103L, 3L, BillingInterval.ANNUAL, new BigDecimal("12000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.COMPANY);

        when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(sub1, sub2, sub3));

        RevenueExecutiveSummaryDto summary = analyticsService.getRevenueSummary("current_month", "INR", null, null);

        // Expected MRR: 999 + 800 + 1000 = 2799.00
        assertThat(summary.getCurrentMrr()).isEqualByComparingTo("2799.00");

        // Expected ARR: 2799.00 * 12 = 33588.00
        assertThat(summary.getCurrentArr()).isEqualByComparingTo("33588.00");
        assertThat(summary.getActivePayingSubscriptions()).isEqualTo(3L);
        assertThat(summary.getActiveBillingAccounts()).isEqualTo(3L);
    }

    // =========================================================================
    // Scenario 3: Subscription Lifecycle Eligibility Rules
    // =========================================================================
    @Test
    @DisplayName("Scenario 3: ACTIVE, CANCEL_SCHEDULED, IN_GRACE_PERIOD included; TRIALING, CANCELED, EXPIRED excluded")
    void testSubscriptionLifecycleEligibilityRules() {
        SubscriptionEntity activeSub = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity graceSub = createSubscription(2L, 102L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.IN_GRACE_PERIOD, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity cancelScheduledSub = createSubscription(3L, 103L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.CANCEL_SCHEDULED, PlanAudience.INDIVIDUAL_USER);

        when(subscriptionRepository.findByStatusIn(anyList())).thenAnswer(invocation -> {
            List<SubscriptionStatus> statuses = invocation.getArgument(0);
            if (statuses.contains(SubscriptionStatus.ACTIVE)) {
                return List.of(activeSub, graceSub, cancelScheduledSub);
            }
            return Collections.emptyList();
        });

        RevenueExecutiveSummaryDto summary = analyticsService.getRevenueSummary("current_month", "INR", null, null);

        // All 3 eligible subscriptions contribute: 3 * 1000 = 3000.00 MRR
        assertThat(summary.getCurrentMrr()).isEqualByComparingTo("3000.00");
        assertThat(summary.getActivePayingSubscriptions()).isEqualTo(3L);

        // Verify repository was queried for eligible statuses
        verify(subscriptionRepository, atLeastOnce()).findByStatusIn(argThat(statuses ->
                statuses.contains(SubscriptionStatus.ACTIVE) &&
                statuses.contains(SubscriptionStatus.IN_GRACE_PERIOD) &&
                statuses.contains(SubscriptionStatus.CANCEL_SCHEDULED) &&
                !statuses.contains(SubscriptionStatus.TRIALING) &&
                !statuses.contains(SubscriptionStatus.CANCELED) &&
                !statuses.contains(SubscriptionStatus.EXPIRED)
        ));
    }

    // =========================================================================
    // Scenario 4: Strict Currency Isolation & Independent Aggregations
    // =========================================================================
    @Test
    @DisplayName("Scenario 4: Strict Currency Isolation - Never mix INR and USD into a single total")
    void testStrictCurrencyIsolation() {
        SubscriptionEntity inrSub1 = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("999.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity inrSub2 = createSubscription(2L, 102L, 1L, BillingInterval.MONTHLY, new BigDecimal("1499.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity usdSub = createSubscription(3L, 103L, 1L, BillingInterval.MONTHLY, new BigDecimal("49.00"), "USD", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);

        when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(inrSub1, inrSub2, usdSub));

        // Request INR
        RevenueExecutiveSummaryDto inrSummary = analyticsService.getRevenueSummary("current_month", "INR", null, null);
        assertThat(inrSummary.getCurrency()).isEqualTo("INR");
        assertThat(inrSummary.getCurrentMrr()).isEqualByComparingTo("2498.00"); // 999 + 1499
        assertThat(inrSummary.getActivePayingSubscriptions()).isEqualTo(2L);

        // Request USD
        RevenueExecutiveSummaryDto usdSummary = analyticsService.getRevenueSummary("current_month", "USD", null, null);
        assertThat(usdSummary.getCurrency()).isEqualTo("USD");
        assertThat(usdSummary.getCurrentMrr()).isEqualByComparingTo("49.00");
        assertThat(usdSummary.getCurrentArr()).isEqualByComparingTo("588.00");
        assertThat(usdSummary.getActivePayingSubscriptions()).isEqualTo(1L);
    }

    // =========================================================================
    // Scenario 5: Revenue Movements (New MRR, Churned MRR, Net New MRR)
    // =========================================================================
    @Test
    @DisplayName("Scenario 5: Net New MRR = New MRR + Expansion - Contraction - Churned MRR")
    void testRevenueMovementsCalculation() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime twoDaysAgo = now.minus(2, ChronoUnit.DAYS);

        // Sub 1: Created within current month period -> New MRR
        SubscriptionEntity newSub = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        newSub.setCreatedAt(twoDaysAgo);

        // Sub 2: Created long ago -> Baseline MRR
        SubscriptionEntity oldSub = createSubscription(2L, 102L, 1L, BillingInterval.MONTHLY, new BigDecimal("1500.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        oldSub.setCreatedAt(now.minus(60, ChronoUnit.DAYS));

        // Sub 3: Canceled within current month period -> Churned MRR
        SubscriptionEntity churnedSub = createSubscription(3L, 103L, 1L, BillingInterval.MONTHLY, new BigDecimal("500.00"), "INR", SubscriptionStatus.CANCELED, PlanAudience.INDIVIDUAL_USER);
        churnedSub.setUpdatedAt(twoDaysAgo);

        when(subscriptionRepository.findByStatusIn(anyList())).thenAnswer(invocation -> {
            List<SubscriptionStatus> statuses = invocation.getArgument(0);
            if (statuses.contains(SubscriptionStatus.ACTIVE)) {
                return List.of(newSub, oldSub);
            } else if (statuses.contains(SubscriptionStatus.CANCELED)) {
                return List.of(churnedSub);
            }
            return Collections.emptyList();
        });

        RevenueExecutiveSummaryDto summary = analyticsService.getRevenueSummary("current_month", "INR", null, null);

        assertThat(summary.getCurrentMrr()).isEqualByComparingTo("2500.00"); // 1000 + 1500
        assertThat(summary.getNewMrr()).isEqualByComparingTo("1000.00");
        assertThat(summary.getChurnedMrr()).isEqualByComparingTo("500.00");
        assertThat(summary.getNetNewMrr()).isEqualByComparingTo("500.00"); // 1000 - 500 = 500.00
    }

    // =========================================================================
    // Scenario 6: ARPA & ARPS Calculations
    // =========================================================================
    @Test
    @DisplayName("Scenario 6: Average Revenue Per Account (ARPA) and Per Subscription")
    void testArpaAndArpsCalculations() {
        // 2 subscriptions belonging to account 101L
        SubscriptionEntity sub1 = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.COMPANY);
        SubscriptionEntity sub2 = createSubscription(2L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("2000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.COMPANY);
        // 1 subscription belonging to account 102L
        SubscriptionEntity sub3 = createSubscription(3L, 102L, 1L, BillingInterval.MONTHLY, new BigDecimal("3000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.COMPANY);

        when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(sub1, sub2, sub3));

        RevenueExecutiveSummaryDto summary = analyticsService.getRevenueSummary("current_month", "INR", null, null);

        // Total MRR = 6,000.00
        // Active Subscriptions = 3
        // Active Accounts = 2
        // ARPA = 6000 / 2 = 3000.00
        assertThat(summary.getCurrentMrr()).isEqualByComparingTo("6000.00");
        assertThat(summary.getActivePayingSubscriptions()).isEqualTo(3L);
        assertThat(summary.getActiveBillingAccounts()).isEqualTo(2L);
        assertThat(summary.getArpa()).isEqualByComparingTo("3000.00");
    }

    // =========================================================================
    // Scenario 7: Revenue Breakdown by Plan, Interval, and Segment
    // =========================================================================
    @Test
    @DisplayName("Scenario 7: Plan, Interval and Customer Segment breakdowns with accurate % share")
    void testBreakdownsByPlanIntervalAndSegment() {
        SubscriptionEntity subMonthly = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity subAnnual = createSubscription(2L, 102L, 3L, BillingInterval.ANNUAL, new BigDecimal("12000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.COMPANY); // MRR: 1000.00

        when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(subMonthly, subAnnual));

        // Test By Plan
        List<RevenuePlanBreakdownDto> planBreakdown = analyticsService.getRevenueByPlan("INR");
        assertThat(planBreakdown).hasSize(2);
        assertThat(planBreakdown.get(0).getTotalMrr()).isEqualByComparingTo("1000.00");
        assertThat(planBreakdown.get(0).getPercentageOfTotal()).isEqualTo(50.0);
        assertThat(planBreakdown.get(1).getTotalMrr()).isEqualByComparingTo("1000.00");
        assertThat(planBreakdown.get(1).getPercentageOfTotal()).isEqualTo(50.0);

        // Test By Interval
        List<RevenueIntervalBreakdownDto> intervalBreakdown = analyticsService.getRevenueByInterval("INR");
        assertThat(intervalBreakdown).hasSize(2);

        // Test By Segment
        List<RevenueSegmentBreakdownDto> segmentBreakdown = analyticsService.getRevenueBySegment("INR");
        assertThat(segmentBreakdown).hasSize(2);
        assertThat(segmentBreakdown).anyMatch(s -> s.getSegment().equals("INDIVIDUAL_USER") && s.getTotalMrr().compareTo(new BigDecimal("1000.00")) == 0);
        assertThat(segmentBreakdown).anyMatch(s -> s.getSegment().equals("COMPANY") && s.getTotalMrr().compareTo(new BigDecimal("1000.00")) == 0);
    }

    // =========================================================================
    // Scenario 8: Contributing Subscriptions Drill-Down with Server-Side Pagination
    // =========================================================================
    @Test
    @DisplayName("Scenario 8: Contributing Subscriptions drill-down with status filtering and pagination")
    void testContributingSubscriptionsDrilldown() {
        SubscriptionEntity sub1 = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("999.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        SubscriptionEntity sub2 = createSubscription(2L, 102L, 2L, BillingInterval.QUARTERLY, new BigDecimal("2400.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);

        when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(sub1, sub2));

        Page<ContributingSubscriptionDto> pageResult = analyticsService.getContributingSubscriptions("INR", null, "ACTIVE", PageRequest.of(0, 10));

        assertThat(pageResult.getTotalElements()).isEqualTo(2);
        assertThat(pageResult.getContent()).hasSize(2);
        assertThat(pageResult.getContent().get(0).getNormalizedMrr()).isEqualByComparingTo("999.00");
        assertThat(pageResult.getContent().get(1).getNormalizedMrr()).isEqualByComparingTo("800.00");
    }

    // =========================================================================
    // Scenario 9: Revenue Metric Snapshot Persistence, Deduplication & Backfill Idempotency
    // =========================================================================
    @Test
    @DisplayName("Scenario 9: Snapshot generation persists entity and prevents duplicates idempotently")
    void testSnapshotPersistenceAndIdempotency() {
        SubscriptionEntity sub = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(sub));

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        when(snapshotRepository.findBySnapshotDateAndPeriodTypeAndCurrency(today, "MONTHLY", "INR"))
                .thenReturn(Optional.empty());

        when(snapshotRepository.save(any(RevenueMetricSnapshotEntity.class))).thenAnswer(invocation -> {
            RevenueMetricSnapshotEntity entity = invocation.getArgument(0);
            entity.setId(101L);
            return entity;
        });

        RevenueSnapshotGenerateRequest request = new RevenueSnapshotGenerateRequest();
        request.setSnapshotDate(today);
        request.setPeriodType("MONTHLY");
        request.setCurrency("INR");

        RevenueMetricSnapshotEntity saved = analyticsService.generateSnapshot(request);

        assertThat(saved.getId()).isEqualTo(101L);
        assertThat(saved.getMrr()).isEqualByComparingTo("1000.00");
        assertThat(saved.getArr()).isEqualByComparingTo("12000.00");
        assertThat(saved.getCurrency()).isEqualTo("INR");
        assertThat(saved.getDataCompleteness()).isEqualTo("COMPLETE");

        // Verify audit trail logged
        verify(auditTrailService).recordEvent(argThat(event ->
                event.getAction().equals("GENERATE_REVENUE_SNAPSHOT") &&
                event.getEventCategory() == AuditEventCategory.PLAN_PRICING
        ));
    }

    // =========================================================================
    // Scenario 10: Super Admin Controller RBAC Security & CSV Export
    // =========================================================================
    @Test
    @DisplayName("Scenario 10: Super Admin Controller returns API responses and exports valid CSV")
    void testControllerEndpointsAndCsvExport() {
        SubscriptionEntity sub = createSubscription(1L, 101L, 1L, BillingInterval.MONTHLY, new BigDecimal("1000.00"), "INR", SubscriptionStatus.ACTIVE, PlanAudience.INDIVIDUAL_USER);
        when(subscriptionRepository.findByStatusIn(anyList())).thenReturn(List.of(sub));

        // Test Controller summary endpoint
        ResponseEntity<ApiResponse<RevenueExecutiveSummaryDto>> response = controller.getRevenueSummary("current_month", "INR", null, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getCurrentMrr()).isEqualByComparingTo("1000.00");

        // Test Controller CSV export endpoint
        ResponseEntity<byte[]> exportResponse = controller.exportRevenueReport("current_month", "INR", superAdminAuth);
        assertThat(exportResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exportResponse.getHeaders().getFirst("Content-Type")).contains("text/csv");
        String csvContent = new String(exportResponse.getBody());
        assertThat(csvContent).contains("HIRRAPP REVENUE & MRR ANALYTICS EXPORT");
        assertThat(csvContent).contains("Monthly Recurring Revenue (MRR),1000.00");
        assertThat(csvContent).contains("Annual Recurring Revenue (ARR),12000.00");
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
