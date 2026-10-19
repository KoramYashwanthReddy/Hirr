package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.PlanLimits;
import com.hyrrapp.modules.billing.domain.model.SubscriptionPlanAggregate;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 02: Subscription Plan Aggregate Unit Tests")
class SubscriptionPlanAggregateTest {

    private SubscriptionPlanAggregate createSamplePlan() {
        return SubscriptionPlanAggregate.builder()
                .id(1L)
                .code("GROWTH_MONTHLY")
                .name("Growth Monthly Plan")
                .description("Designed for growing companies")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(Money.of(BigDecimal.valueOf(4999), "INR"))
                .trialPeriodDays(14)
                .limits(new PlanLimits(50, 500, 10, Map.of("tier", "GROWTH")))
                .status(PlanStatus.ACTIVE)
                .displayOrder(2)
                .build();
    }

    @Test
    @DisplayName("Should successfully construct plan aggregate when valid")
    void shouldConstructValidPlanAggregate() {
        SubscriptionPlanAggregate plan = createSamplePlan();

        assertNotNull(plan);
        assertEquals("GROWTH_MONTHLY", plan.getCode());
        assertEquals("Growth Monthly Plan", plan.getName());
        assertEquals(PlanAudience.COMPANY, plan.getAudience());
        assertEquals(BillingInterval.MONTHLY, plan.getBillingInterval());
        assertEquals(Money.of(4999, "INR"), plan.getPrice());
        assertEquals(14, plan.getTrialPeriodDays());
        assertTrue(plan.isAvailableForPurchase());
        assertEquals(50, plan.getLimits().getMaxActiveJobs());
    }

    @Test
    @DisplayName("Invariant: Should reject plan code with illegal characters")
    void shouldRejectIllegalPlanCode() {
        assertThrows(InvalidPlanConfigurationException.class, () ->
                SubscriptionPlanAggregate.builder()
                        .code("INVALID CODE WITH SPACES!")
                        .name("Invalid Plan")
                        .audience(PlanAudience.COMPANY)
                        .billingInterval(BillingInterval.MONTHLY)
                        .price(Money.of(999, "INR"))
                        .build());
    }

    @Test
    @DisplayName("Invariant: Should reject blank plan name")
    void shouldRejectBlankPlanName() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                SubscriptionPlanAggregate.builder()
                        .code("VALID_CODE")
                        .name("   ")
                        .audience(PlanAudience.COMPANY)
                        .billingInterval(BillingInterval.MONTHLY)
                        .price(Money.of(999, "INR"))
                        .build());
    }

    @Test
    @DisplayName("Invariant: Should reject negative trial period")
    void shouldRejectNegativeTrialPeriod() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                SubscriptionPlanAggregate.builder()
                        .code("VALID_CODE")
                        .name("Valid Plan")
                        .audience(PlanAudience.COMPANY)
                        .billingInterval(BillingInterval.MONTHLY)
                        .price(Money.of(999, "INR"))
                        .trialPeriodDays(-5)
                        .build());
    }

    @Test
    @DisplayName("Lifecycle: Archiving a plan prevents reactivation")
    void shouldPreventReactivationOfArchivedPlan() {
        SubscriptionPlanAggregate plan = createSamplePlan();

        plan.archive();
        assertEquals(PlanStatus.ARCHIVED, plan.getStatus());
        assertFalse(plan.isAvailableForPurchase());

        assertThrows(InvalidPlanConfigurationException.class, plan::activate);
        assertThrows(InvalidPlanConfigurationException.class, plan::deactivate);
    }

    @Test
    @DisplayName("Mutations: Updating presentation metadata, pricing, and limits")
    void shouldUpdatePlanPropertiesProperly() {
        SubscriptionPlanAggregate plan = createSamplePlan();

        plan.updatePresentation("Updated Growth Plan", "New description", 5);
        assertEquals("Updated Growth Plan", plan.getName());
        assertEquals("New description", plan.getDescription());
        assertEquals(5, plan.getDisplayOrder());

        plan.updatePricing(Money.of(5499, "INR"));
        assertEquals(Money.of(5499, "INR"), plan.getPrice());

        PlanLimits newLimits = new PlanLimits(100, 1000, 20, Map.of("tier", "EXPANDED"));
        plan.updateLimits(newLimits);
        assertEquals(100, plan.getLimits().getMaxActiveJobs());
    }
}
