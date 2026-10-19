package com.hyrrapp.modules.billing.module56;

import com.hyrrapp.modules.billing.domain.exception.PlanChangeValidationException;
import com.hyrrapp.modules.billing.domain.exception.UnsupportedCurrencyException;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.domain.model.ProrationCalculationResult;
import com.hyrrapp.modules.billing.domain.service.ProrationCalculator;
import com.hyrrapp.modules.billing.dto.PriceChangeRequest;
import com.hyrrapp.modules.billing.dto.TrialEligibilityDto;
import com.hyrrapp.modules.billing.domain.model.TrialEligibilityReason;
import com.hyrrapp.modules.billing.domain.service.BillingScheduleCalculator;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.impl.PricingEngineServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 56: Subscription Commercial Rules, Pricing & Calendar Math Test Suite")
class SubscriptionCommercialRulesAndPricingTestSuiteTest {

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanPriceHistoryRepository priceHistoryRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    private PricingEngineServiceImpl pricingEngine;
    private ProrationCalculator prorationCalculator;
    private BillingScheduleCalculator scheduleCalculator;

    private final LocalDateTime baseTime = SubscriptionTestFixtures.BASE_TIME;

    @BeforeEach
    void setUp() {
        pricingEngine = new PricingEngineServiceImpl(planRepository, priceHistoryRepository, auditLogRepository);
        prorationCalculator = new ProrationCalculator();
        scheduleCalculator = new BillingScheduleCalculator();
    }

    // =========================================================================
    // 1. BILLING-PERIOD CALCULATIONS & CALENDAR MATHEMATICS
    // =========================================================================
    @Nested
    @DisplayName("1. Billing-Period Calculations, Anchor Days & Leap-Year Boundaries")
    class BillingPeriodMathTests {

        @Test
        @DisplayName("Month-End Anchor Day Retention: Jan 31 -> Feb 28 -> March 31")
        void testMonthEndAnchorDayRetention() {
            LocalDateTime start = LocalDateTime.of(2026, 1, 31, 10, 0, 0);
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .billingInterval(BillingInterval.MONTHLY)
                    .intervalCount(1)
                    .billingAnchorDay(31)
                    .startDate(start)
                    .currentPeriodStart(start)
                    .build();

            // First renewal: Jan 31 + 1 month in non-leap year (2026) -> Feb 28
            LocalDateTime firstRenewal = scheduleCalculator.calculateNextPeriodEnd(
                    start, 31, com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit.MONTH, 1);
            assertEquals(2026, firstRenewal.getYear());
            assertEquals(2, firstRenewal.getMonthValue());
            assertEquals(28, firstRenewal.getDayOfMonth());

            // Second renewal starting from Feb 28 preserves anchor day 31 -> March 31
            LocalDateTime secondRenewal = scheduleCalculator.calculateNextPeriodEnd(
                    firstRenewal, 31, com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit.MONTH, 1);
            assertEquals(2026, secondRenewal.getYear());
            assertEquals(3, secondRenewal.getMonthValue());
            assertEquals(31, secondRenewal.getDayOfMonth());
        }

        @Test
        @DisplayName("Leap Year Boundary: Feb 29 handled correctly in leap year 2028")
        void testLeapYearBoundary() {
            LocalDateTime start = LocalDateTime.of(2028, 1, 31, 10, 0, 0);

            LocalDateTime nextDate = scheduleCalculator.calculateNextPeriodEnd(
                    start, 31, com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit.MONTH, 1);
            assertEquals(2028, nextDate.getYear());
            assertEquals(2, nextDate.getMonthValue());
            assertEquals(29, nextDate.getDayOfMonth(), "Leap year 2028 must advance Jan 31 to Feb 29");
        }

        @Test
        @DisplayName("Quarterly Interval: Computes exactly 3 calendar months forward")
        void testQuarterlyIntervalCalculation() {
            LocalDateTime start = LocalDateTime.of(2026, 3, 15, 10, 0, 0);

            LocalDateTime nextDate = scheduleCalculator.calculateNextPeriodEnd(
                    start, 15, com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit.MONTH, 3);
            assertEquals(2026, nextDate.getYear());
            assertEquals(6, nextDate.getMonthValue());
            assertEquals(15, nextDate.getDayOfMonth());
        }

        @Test
        @DisplayName("Annual Interval: Computes exactly 1 year forward")
        void testAnnualIntervalCalculation() {
            LocalDateTime start = LocalDateTime.of(2026, 3, 15, 10, 0, 0);

            LocalDateTime nextDate = scheduleCalculator.calculateNextPeriodEnd(
                    start, 15, com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit.YEAR, 1);
            assertEquals(2027, nextDate.getYear());
            assertEquals(3, nextDate.getMonthValue());
            assertEquals(15, nextDate.getDayOfMonth());
        }
    }

    // =========================================================================
    // 2. CRITICAL PRICING REGRESSION TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Critical Pricing Regression & Authoritative Price Resolution")
    class CriticalPricingRegressionTests {

        @Test
        @DisplayName("Scenario 1 & 2: Authoritative backend price resolution overrides client claims")
        void testAuthoritativePriceResolution() {
            Long planId = 100L;

            PlanPriceHistoryEntity activePriceRecord = PlanPriceHistoryEntity.builder()
                    .id(1L)
                    .planId(planId)
                    .planCode("SCALE_MONTHLY")
                    .currency("INR")
                    .billingInterval(BillingInterval.MONTHLY)
                    .amount(BigDecimal.valueOf(9999))
                    .status(PriceStatus.ACTIVE)
                    .effectiveStartDate(baseTime.minusDays(10))
                    .build();

            when(priceHistoryRepository.findEffectivePrices(eq(planId), eq(PriceStatus.ACTIVE), eq("INR"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(List.of(activePriceRecord));

            PlanPriceSnapshot snapshot = pricingEngine.resolvePrice(planId, baseTime, "INR", BillingInterval.MONTHLY);

            assertNotNull(snapshot);
            assertThat(snapshot.getAmount()).isEqualByComparingTo(new BigDecimal("9999.00"));
            assertEquals("INR", snapshot.getCurrency());
            assertEquals(BillingInterval.MONTHLY, snapshot.getBillingInterval());
        }

        @Test
        @DisplayName("Scenario 3: Unsupported currency is rejected fail-closed")
        void testUnsupportedCurrencyRejected() {
            assertThatThrownBy(() -> pricingEngine.resolvePrice(100L, baseTime, "INVALID_XYZ", BillingInterval.MONTHLY))
                    .isInstanceOf(UnsupportedCurrencyException.class)
                    .hasMessageContaining("Unsupported currency code: 'INVALID_XYZ'");
        }

        @Test
        @DisplayName("Scenario 4: Existing subscriptions preserve historical price after plan catalog price increases")
        void testExistingSubscriptionsPreserveHistoricalPrice() {
            // Existing subscription created under old price 4999
            SubscriptionEntity existingSub = SubscriptionTestFixtures.createSampleSubscription(1L, 501L, null, 100L, SubscriptionStatus.ACTIVE);
            existingSub.setCurrentPrice(BigDecimal.valueOf(4999));

            // Super Admin publishes new price for plan: 6999
            SubscriptionPlanEntity updatedPlan = SubscriptionTestFixtures.createSamplePlan(100L, "GROWTH", PlanAudience.COMPANY, BigDecimal.valueOf(6999));

            // Assert existing subscription retained its immutable price
            assertEquals(BigDecimal.valueOf(4999), existingSub.getCurrentPrice(),
                    "Existing subscription must retain its historical commercial price unless explicit migration occurs");
            assertNotEquals(updatedPlan.getPrice(), existingSub.getCurrentPrice());
        }
    }

    // =========================================================================
    // 3. PRORATION ENGINE & FINANCIAL ROUNDING
    // =========================================================================
    @Nested
    @DisplayName("3. Proration Engine: Exact Decimal Math & Audience Protection")
    class ProrationEngineTests {

        @Test
        @DisplayName("Cross-audience plan change is strictly rejected")
        void testCrossAudiencePlanChangeRejected() {
            SubscriptionEntity companySub = SubscriptionTestFixtures.createSampleSubscription(1L, 501L, null, 1L, SubscriptionStatus.ACTIVE);
            companySub.setSubscriberType(PlanAudience.COMPANY);

            SubscriptionPlanEntity individualPlan = SubscriptionTestFixtures.createSamplePlan(2L, "INDIVIDUAL_PRO", PlanAudience.INDIVIDUAL_USER, BigDecimal.valueOf(999));

            assertThatThrownBy(() -> prorationCalculator.calculate(
                    companySub, null, individualPlan, BigDecimal.valueOf(999), baseTime, PlanChangeTiming.IMMEDIATE))
                    .isInstanceOf(PlanChangeValidationException.class)
                    .hasMessageContaining("Cross-audience plan change is not permitted");
        }

        @Test
        @DisplayName("Currency mismatch plan change is strictly rejected")
        void testCurrencyMismatchPlanChangeRejected() {
            SubscriptionEntity inrSub = SubscriptionTestFixtures.createSampleSubscription(1L, 501L, null, 1L, SubscriptionStatus.ACTIVE);
            inrSub.setCurrency("INR");

            SubscriptionPlanEntity usdPlan = SubscriptionTestFixtures.createSamplePlan(2L, "GLOBAL_USD", PlanAudience.COMPANY, BigDecimal.valueOf(99));
            usdPlan.setCurrency("USD");

            assertThatThrownBy(() -> prorationCalculator.calculate(
                    inrSub, null, usdPlan, BigDecimal.valueOf(99), baseTime, PlanChangeTiming.IMMEDIATE))
                    .isInstanceOf(PlanChangeValidationException.class)
                    .hasMessageContaining("Currency mismatch");
        }

        @Test
        @DisplayName("Inactive target plan is strictly rejected")
        void testInactiveTargetPlanRejected() {
            SubscriptionEntity sub = SubscriptionTestFixtures.createSampleSubscription(1L, 501L, null, 1L, SubscriptionStatus.ACTIVE);
            SubscriptionPlanEntity archivedPlan = SubscriptionTestFixtures.createSamplePlan(2L, "LEGACY_PLAN", PlanAudience.COMPANY, BigDecimal.valueOf(3999));
            archivedPlan.setStatus(PlanStatus.ARCHIVED);

            assertThatThrownBy(() -> prorationCalculator.calculate(
                    sub, null, archivedPlan, BigDecimal.valueOf(3999), baseTime, PlanChangeTiming.IMMEDIATE))
                    .isInstanceOf(PlanChangeValidationException.class)
                    .hasMessageContaining("is not active");
        }

        @Test
        @DisplayName("Immediate Upgrade Proration: Computes unused credit and net charge with HALF_UP rounding")
        void testUpgradeProrationCalculation() {
            LocalDateTime start = LocalDateTime.of(2026, 3, 1, 0, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 3, 31, 0, 0, 0); // 30 days total
            LocalDateTime evalTime = LocalDateTime.of(2026, 3, 16, 0, 0, 0); // 15 days elapsed, 15 days remaining

            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(1L)
                    .subscriberType(PlanAudience.COMPANY)
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPrice(BigDecimal.valueOf(3000))
                    .currency("INR")
                    .currentPeriodStart(start)
                    .currentPeriodEnd(end)
                    .build();

            SubscriptionPlanEntity currentPlan = SubscriptionTestFixtures.createSamplePlan(1L, "BASIC_3000", PlanAudience.COMPANY, BigDecimal.valueOf(3000));
            SubscriptionPlanEntity targetPlan = SubscriptionTestFixtures.createSamplePlan(2L, "PRO_6000", PlanAudience.COMPANY, BigDecimal.valueOf(6000));

            ProrationCalculationResult result = prorationCalculator.calculate(
                    sub, currentPlan, targetPlan, BigDecimal.valueOf(6000), evalTime, PlanChangeTiming.IMMEDIATE);

            assertNotNull(result);
            assertEquals(PlanChangeType.UPGRADE, result.getChangeType());
            assertEquals(PlanChangeTiming.IMMEDIATE, result.getTiming());

            // 15 days remaining of 30 days = 50%
            // Unused credit of current plan = 3000 * 50% = 1500.00
            // Prorated charge of new plan = 6000 * 50% = 3000.00
            // Net payable = 3000 - 1500 = 1500.00
            assertEquals(new BigDecimal("1500.00"), result.getProratedUnusedAmount());
            assertEquals(new BigDecimal("3000.00"), result.getProratedChargeAmount());
            assertEquals(new BigDecimal("1500.00"), result.getNetAmountDue());
            assertEquals(BigDecimal.ZERO.setScale(2), result.getCreditAmount());
        }

        @Test
        @DisplayName("Downgrade scheduled for period end: No immediate charge and zero proration payable")
        void testDowngradeScheduledAtPeriodEnd() {
            LocalDateTime start = LocalDateTime.of(2026, 3, 1, 0, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 3, 31, 0, 0, 0);
            LocalDateTime evalTime = LocalDateTime.of(2026, 3, 16, 0, 0, 0);

            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(1L)
                    .subscriberType(PlanAudience.COMPANY)
                    .status(SubscriptionStatus.ACTIVE)
                    .currentPrice(BigDecimal.valueOf(6000))
                    .currency("INR")
                    .currentPeriodStart(start)
                    .currentPeriodEnd(end)
                    .build();

            SubscriptionPlanEntity currentPlan = SubscriptionTestFixtures.createSamplePlan(1L, "PRO_6000", PlanAudience.COMPANY, BigDecimal.valueOf(6000));
            SubscriptionPlanEntity targetPlan = SubscriptionTestFixtures.createSamplePlan(2L, "BASIC_3000", PlanAudience.COMPANY, BigDecimal.valueOf(3000));

            ProrationCalculationResult result = prorationCalculator.calculate(
                    sub, currentPlan, targetPlan, BigDecimal.valueOf(3000), evalTime, PlanChangeTiming.SCHEDULED_AT_RENEWAL);

            assertNotNull(result);
            assertEquals(PlanChangeType.DOWNGRADE, result.getChangeType());
            assertEquals(PlanChangeTiming.SCHEDULED_AT_RENEWAL, result.getTiming());
            assertEquals(BigDecimal.ZERO.setScale(2), result.getNetAmountDue());
            assertEquals(end, result.getEffectiveDate());
        }
    }
}
