package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.event.SubscriptionActivatedEvent;
import com.hyrrapp.modules.billing.domain.event.SubscriptionCanceledEvent;
import com.hyrrapp.modules.billing.domain.event.SubscriptionRenewedEvent;
import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.exception.SubscriptionLifecycleException;
import com.hyrrapp.modules.billing.domain.exception.TenantMismatchException;
import com.hyrrapp.modules.billing.domain.model.*;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 02: Subscription Aggregate Unit Tests")
class SubscriptionAggregateTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 1, 1, 12, 0);

    private SubscriptionAggregate createSampleAggregate() {
        return SubscriptionAggregate.builder()
                .id(100L)
                .customer(CustomerReference.company(501L))
                .planId(1L)
                .planCode("GROWTH_MONTHLY")
                .status(SubscriptionStatus.ACTIVE)
                .billingPeriod(BillingPeriod.of(now, now.plusMonths(1)))
                .currentPrice(Money.of(BigDecimal.valueOf(4999), "INR"))
                .build();
    }

    @Test
    @DisplayName("Should successfully construct aggregate when all invariants are satisfied")
    void shouldConstructValidAggregate() {
        SubscriptionAggregate sub = createSampleAggregate();

        assertNotNull(sub);
        assertEquals(100L, sub.getId());
        assertEquals(501L, sub.getCustomer().getCustomerId());
        assertEquals(PlanAudience.COMPANY, sub.getCustomer().getAudience());
        assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
        assertTrue(sub.isEntitled());
        assertEquals(Money.of(4999, "INR"), sub.getCurrentPrice());
    }

    @Test
    @DisplayName("Invariant: Should reject aggregate creation with null CustomerReference")
    void shouldRejectNullCustomerReference() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                SubscriptionAggregate.builder()
                        .id(100L)
                        .customer(null)
                        .planId(1L)
                        .billingPeriod(BillingPeriod.of(now, now.plusMonths(1)))
                        .currentPrice(Money.of(4999, "INR"))
                        .build());
    }

    @Test
    @DisplayName("Invariant: Should reject aggregate creation with null or negative planId")
    void shouldRejectInvalidPlanId() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                SubscriptionAggregate.builder()
                        .id(100L)
                        .customer(CustomerReference.company(501L))
                        .planId(-1L)
                        .billingPeriod(BillingPeriod.of(now, now.plusMonths(1)))
                        .currentPrice(Money.of(4999, "INR"))
                        .build());
    }

    @Test
    @DisplayName("Invariant: Should reject inverted billing period dates")
    void shouldRejectInvertedBillingPeriod() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                BillingPeriod.of(now.plusDays(30), now));
    }

    @Test
    @DisplayName("Invariant: Should reject inverted trial period dates")
    void shouldRejectInvertedTrialPeriod() {
        assertThrows(InvalidDomainInvariantException.class, () ->
                TrialPeriod.of(now.plusDays(14), now));
    }

    @Test
    @DisplayName("Tenancy Isolation: Should reject cross-tenant subscription access")
    void shouldEnforceTenancyIsolation() {
        SubscriptionAggregate sub = createSampleAggregate();

        // Valid owner check
        assertDoesNotThrow(() -> sub.assertOwnership(501L, PlanAudience.COMPANY));

        // Different tenant ID
        assertThrows(TenantMismatchException.class, () ->
                sub.assertOwnership(999L, PlanAudience.COMPANY));

        // Different audience type
        assertThrows(TenantMismatchException.class, () ->
                sub.assertOwnership(501L, PlanAudience.INDIVIDUAL_USER));
    }

    @Test
    @DisplayName("Lifecycle: Immediate cancellation should set CANCELED and record event")
    void shouldHandleImmediateCancellation() {
        SubscriptionAggregate sub = createSampleAggregate();

        sub.cancel("Switching provider", true, now);

        assertEquals(SubscriptionStatus.CANCELED, sub.getStatus());
        assertEquals(now, sub.getCanceledAt());
        assertEquals("Switching provider", sub.getCancellationReason());
        assertFalse(sub.isAutoRenew());
        assertFalse(sub.isEntitled());

        assertEquals(1, sub.getDomainEvents().size());
        assertInstanceOf(SubscriptionCanceledEvent.class, sub.getDomainEvents().get(0));
        SubscriptionCanceledEvent event = (SubscriptionCanceledEvent) sub.getDomainEvents().get(0);
        assertTrue(event.isImmediate());
        assertEquals("Switching provider", event.getCancellationReason());
    }

    @Test
    @DisplayName("Lifecycle: Scheduled cancellation should retain entitlement until period end")
    void shouldHandleScheduledCancellation() {
        SubscriptionAggregate sub = createSampleAggregate();

        sub.cancel("Will not renew", false, now);

        assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, sub.getStatus());
        assertEquals(now, sub.getCanceledAt());
        assertFalse(sub.isAutoRenew());
        assertTrue(sub.isEntitled()); // Still entitled during paid period

        assertEquals(1, sub.getDomainEvents().size());
        assertInstanceOf(SubscriptionCanceledEvent.class, sub.getDomainEvents().get(0));
        SubscriptionCanceledEvent event = (SubscriptionCanceledEvent) sub.getDomainEvents().get(0);
        assertFalse(event.isImmediate());
    }

    @Test
    @DisplayName("Lifecycle: Renewal should advance billing period and emit event")
    void shouldHandleRenewal() {
        SubscriptionAggregate sub = createSampleAggregate();

        BillingPeriod nextPeriod = BillingPeriod.of(now.plusMonths(1), now.plusMonths(2));
        Money renewedPrice = Money.of(5499, "INR");

        sub.renew(nextPeriod, renewedPrice);

        assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
        assertEquals(nextPeriod, sub.getBillingPeriod());
        assertEquals(renewedPrice, sub.getCurrentPrice());
        assertEquals("PAID", sub.getPaymentStatus());
        assertEquals(0, sub.getRetryCount());

        assertEquals(1, sub.getDomainEvents().size());
        assertInstanceOf(SubscriptionRenewedEvent.class, sub.getDomainEvents().get(0));
    }

    @Test
    @DisplayName("Lifecycle: Terminated subscription cannot be renewed or activated")
    void shouldRejectTerminatedSubscriptionRenewal() {
        SubscriptionAggregate sub = createSampleAggregate();
        sub.cancel("Done", true, now);

        BillingPeriod nextPeriod = BillingPeriod.of(now.plusMonths(1), now.plusMonths(2));
        assertThrows(SubscriptionLifecycleException.class, () ->
                sub.renew(nextPeriod, Money.of(4999, "INR")));

        assertThrows(SubscriptionLifecycleException.class, () ->
                sub.activate(now));
    }

    @Test
    @DisplayName("Grace Period: Payment failure tracks retries and grace status")
    void shouldHandlePaymentFailureAndGracePeriod() {
        SubscriptionAggregate sub = createSampleAggregate();

        LocalDateTime graceEnd = LocalDateTime.now().plusDays(3);
        sub.recordPaymentFailure("Card expired", graceEnd);

        assertEquals("FAILED", sub.getPaymentStatus());
        assertEquals(1, sub.getRetryCount());
        assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, sub.getStatus());
        assertTrue(sub.isEntitled());

        // Successful payment recovery
        sub.recordPaymentSuccess();
        assertEquals("PAID", sub.getPaymentStatus());
        assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
        assertEquals(0, sub.getRetryCount());
    }
}
