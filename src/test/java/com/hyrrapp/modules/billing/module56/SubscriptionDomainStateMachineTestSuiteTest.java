package com.hyrrapp.modules.billing.module56;

import com.hyrrapp.modules.billing.domain.event.SubscriptionActivatedEvent;
import com.hyrrapp.modules.billing.domain.event.SubscriptionCanceledEvent;
import com.hyrrapp.modules.billing.domain.event.SubscriptionRenewedEvent;
import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.domain.exception.InvalidSubscriptionTransitionException;
import com.hyrrapp.modules.billing.domain.exception.SubscriptionLifecycleException;
import com.hyrrapp.modules.billing.domain.model.BillingPeriod;
import com.hyrrapp.modules.billing.domain.model.CustomerReference;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.SubscriptionAggregate;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 56: Subscription Domain State-Machine & Lifecycle Transitions Test Suite")
class SubscriptionDomainStateMachineTestSuiteTest {

    private SubscriptionTransitionPolicy transitionPolicy;
    private final LocalDateTime now = SubscriptionTestFixtures.BASE_TIME;

    @BeforeEach
    void setUp() {
        transitionPolicy = new SubscriptionTransitionPolicy();
    }

    // =========================================================================
    // 1. TRANSITION MATRIX: VALID TRANSITIONS (FULL 9-STATE VERIFICATION)
    // =========================================================================
    @Nested
    @DisplayName("1. Authoritative State Transition Matrix - Permitted Transitions")
    class PermittedTransitionsTests {

        @Test
        @DisplayName("INCOMPLETE: Permitted to ACTIVE, TRIALING, CANCELED, EXPIRED")
        void testIncompletePermittedTransitions() {
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.ACTIVE));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.TRIALING));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.CANCELED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.EXPIRED));

            assertDoesNotThrow(() -> transitionPolicy.assertTransitionPermitted(1L, SubscriptionStatus.INCOMPLETE, SubscriptionStatus.ACTIVE));
            assertDoesNotThrow(() -> transitionPolicy.assertTransitionPermitted(1L, SubscriptionStatus.INCOMPLETE, SubscriptionStatus.TRIALING));
            assertDoesNotThrow(() -> transitionPolicy.assertTransitionPermitted(1L, SubscriptionStatus.INCOMPLETE, SubscriptionStatus.CANCELED));
            assertDoesNotThrow(() -> transitionPolicy.assertTransitionPermitted(1L, SubscriptionStatus.INCOMPLETE, SubscriptionStatus.EXPIRED));
        }

        @Test
        @DisplayName("TRIALING: Permitted to ACTIVE (conversion), CANCEL_SCHEDULED, CANCELED, EXPIRED")
        void testTrialingPermittedTransitions() {
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.ACTIVE));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.CANCEL_SCHEDULED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.CANCELED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.EXPIRED));
        }

        @Test
        @DisplayName("ACTIVE: Permitted to ACTIVE (self/renewal), IN_GRACE_PERIOD, PAST_DUE, CANCEL_SCHEDULED, CANCELED, EXPIRED, SUSPENDED")
        void testActivePermittedTransitions() {
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.ACTIVE), "ACTIVE self-transition must be permitted");
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.IN_GRACE_PERIOD));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.PAST_DUE));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCEL_SCHEDULED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCELED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.EXPIRED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.SUSPENDED));
        }

        @Test
        @DisplayName("IN_GRACE_PERIOD: Permitted to ACTIVE (recovery), PAST_DUE, CANCEL_SCHEDULED, CANCELED, EXPIRED")
        void testInGracePeriodPermittedTransitions() {
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.IN_GRACE_PERIOD, SubscriptionStatus.ACTIVE));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.IN_GRACE_PERIOD, SubscriptionStatus.PAST_DUE));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.IN_GRACE_PERIOD, SubscriptionStatus.CANCEL_SCHEDULED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.IN_GRACE_PERIOD, SubscriptionStatus.CANCELED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.IN_GRACE_PERIOD, SubscriptionStatus.EXPIRED));
        }

        @Test
        @DisplayName("PAST_DUE: Permitted to ACTIVE (recovery), CANCELED, EXPIRED")
        void testPastDuePermittedTransitions() {
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.PAST_DUE, SubscriptionStatus.ACTIVE));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.PAST_DUE, SubscriptionStatus.CANCELED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.PAST_DUE, SubscriptionStatus.EXPIRED));
        }

        @Test
        @DisplayName("CANCEL_SCHEDULED: Permitted to ACTIVE (revocation/resume), CANCELED (force immediate), EXPIRED")
        void testCancelScheduledPermittedTransitions() {
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.ACTIVE));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.CANCELED));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.EXPIRED));
        }

        @Test
        @DisplayName("SUSPENDED: Permitted to ACTIVE (reinstatement), CANCELED (termination)")
        void testSuspendedPermittedTransitions() {
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.SUSPENDED, SubscriptionStatus.ACTIVE));
            assertTrue(transitionPolicy.isPermitted(SubscriptionStatus.SUSPENDED, SubscriptionStatus.CANCELED));
        }
    }

    // =========================================================================
    // 2. TRANSITION MATRIX: INVALID AND FORBIDDEN TRANSITIONS
    // =========================================================================
    @Nested
    @DisplayName("2. Prohibited Transitions & Terminal Invariance Enforcement")
    class ProhibitedTransitionsTests {

        @Test
        @DisplayName("TERMINAL STATES: CANCELED and EXPIRED cannot transition to any other status")
        void testTerminalStatesCannotTransition() {
            assertTrue(transitionPolicy.isTerminal(SubscriptionStatus.CANCELED));
            assertTrue(transitionPolicy.isTerminal(SubscriptionStatus.EXPIRED));

            for (SubscriptionStatus target : SubscriptionStatus.values()) {
                assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.CANCELED, target),
                        "CANCELED must not transition to " + target);
                assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.EXPIRED, target),
                        "EXPIRED must not transition to " + target);

                assertThatThrownBy(() -> transitionPolicy.assertTransitionPermitted(999L, SubscriptionStatus.CANCELED, target))
                        .isInstanceOf(InvalidSubscriptionTransitionException.class)
                        .hasMessageContaining("terminal state CANCELED");

                assertThatThrownBy(() -> transitionPolicy.assertTransitionPermitted(999L, SubscriptionStatus.EXPIRED, target))
                        .isInstanceOf(InvalidSubscriptionTransitionException.class)
                        .hasMessageContaining("terminal state EXPIRED");
            }
        }

        @Test
        @DisplayName("Illegal Shortcuts: Active cannot regress to Trialing or Incomplete")
        void testActiveCannotRegressToTrialingOrIncomplete() {
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.TRIALING));
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.INCOMPLETE));

            assertThatThrownBy(() -> transitionPolicy.assertTransitionPermitted(10L, SubscriptionStatus.ACTIVE, SubscriptionStatus.TRIALING))
                    .isInstanceOf(InvalidSubscriptionTransitionException.class);
        }

        @Test
        @DisplayName("Illegal Shortcuts: Trialing cannot jump directly to In Grace Period or Past Due without billing")
        void testTrialingCannotJumpToGraceOrPastDue() {
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.IN_GRACE_PERIOD));
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.PAST_DUE));
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.SUSPENDED));
        }

        @Test
        @DisplayName("Illegal Shortcuts: Past Due cannot transition back into Grace Period")
        void testPastDueCannotTransitionToGracePeriod() {
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.PAST_DUE, SubscriptionStatus.IN_GRACE_PERIOD));
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.PAST_DUE, SubscriptionStatus.TRIALING));
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.PAST_DUE, SubscriptionStatus.INCOMPLETE));
        }

        @Test
        @DisplayName("Self-transitions forbidden for non-ACTIVE states")
        void testSelfTransitionsForbiddenExceptActive() {
            for (SubscriptionStatus status : SubscriptionStatus.values()) {
                if (status == SubscriptionStatus.ACTIVE) {
                    assertTrue(transitionPolicy.isPermitted(status, status), "ACTIVE must allow self-transition");
                } else {
                    assertFalse(transitionPolicy.isPermitted(status, status),
                            "Status " + status + " must NOT permit self-transition");
                }
            }
        }

        @Test
        @DisplayName("Null safety: Null transitions evaluate to false")
        void testNullSafety() {
            assertFalse(transitionPolicy.isPermitted(null, SubscriptionStatus.ACTIVE));
            assertFalse(transitionPolicy.isPermitted(SubscriptionStatus.ACTIVE, null));
            assertFalse(transitionPolicy.isPermitted(null, null));
            assertFalse(transitionPolicy.isTerminal(null));
            assertFalse(transitionPolicy.isEntitled(null));
            assertFalse(transitionPolicy.canBeBilled(null));
            assertEquals("Unknown", transitionPolicy.getStatusDescription(null));
        }
    }

    // =========================================================================
    // 3. ENTITLEMENT & BILLABILITY POLICIES
    // =========================================================================
    @Nested
    @DisplayName("3. Entitled and Billable States Classification")
    class EntitlementAndBillabilityTests {

        @Test
        @DisplayName("Entitled States: ACTIVE, TRIALING, CANCEL_SCHEDULED, IN_GRACE_PERIOD")
        void testEntitledStates() {
            Set<SubscriptionStatus> expectedEntitled = EnumSet.of(
                    SubscriptionStatus.ACTIVE,
                    SubscriptionStatus.TRIALING,
                    SubscriptionStatus.CANCEL_SCHEDULED,
                    SubscriptionStatus.IN_GRACE_PERIOD
            );

            for (SubscriptionStatus status : SubscriptionStatus.values()) {
                if (expectedEntitled.contains(status)) {
                    assertTrue(transitionPolicy.isEntitled(status), status + " must be entitled");
                } else {
                    assertFalse(transitionPolicy.isEntitled(status), status + " must NOT be entitled");
                }
            }
        }

        @Test
        @DisplayName("Billable States: ACTIVE, IN_GRACE_PERIOD, PAST_DUE")
        void testBillableStates() {
            Set<SubscriptionStatus> expectedBillable = EnumSet.of(
                    SubscriptionStatus.ACTIVE,
                    SubscriptionStatus.IN_GRACE_PERIOD,
                    SubscriptionStatus.PAST_DUE
            );

            for (SubscriptionStatus status : SubscriptionStatus.values()) {
                if (expectedBillable.contains(status)) {
                    assertTrue(transitionPolicy.canBeBilled(status), status + " must be billable");
                } else {
                    assertFalse(transitionPolicy.canBeBilled(status), status + " must NOT be billable");
                }
            }
        }
    }

    // =========================================================================
    // 4. AGGREGATE STATE MACHINE & DOMAIN EVENTS INTEGRITY
    // =========================================================================
    @Nested
    @DisplayName("4. Subscription Aggregate Domain State-Machine & Events")
    class AggregateLifecycleTests {

        @Test
        @DisplayName("Activation: Transitions to ACTIVE, clears retries, and registers SubscriptionActivatedEvent")
        void testActivateAggregate() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(101L, 501L, true, SubscriptionStatus.TRIALING);

            sub.activate(now);

            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
            assertEquals("PAID", sub.getPaymentStatus());
            assertEquals(0, sub.getRetryCount());
            assertNull(sub.getGracePeriodEndDate());
            assertTrue(sub.isEntitled());

            assertThat(sub.getDomainEvents())
                    .hasSize(1)
                    .first()
                    .isInstanceOf(SubscriptionActivatedEvent.class);

            SubscriptionActivatedEvent event = (SubscriptionActivatedEvent) sub.getDomainEvents().get(0);
            assertEquals("101", event.getAggregateId());
            assertEquals(501L, event.getCustomer().getCustomerId());
            assertEquals(Money.of(4999, "INR"), event.getPrice());
        }

        @Test
        @DisplayName("Cannot activate terminated subscription (CANCELED or EXPIRED)")
        void testCannotActivateTerminatedSubscription() {
            SubscriptionAggregate canceledSub = SubscriptionAggregate.builder()
                    .id(102L)
                    .customer(CustomerReference.company(501L))
                    .planId(1L)
                    .status(SubscriptionStatus.CANCELED)
                    .billingPeriod(BillingPeriod.of(now, now.plusMonths(1)))
                    .currentPrice(Money.of(4999, "INR"))
                    .canceledAt(now.minusDays(2))
                    .build();

            assertThatThrownBy(() -> canceledSub.activate(now))
                    .isInstanceOf(SubscriptionLifecycleException.class)
                    .hasMessageContaining("Cannot activate a terminated subscription");

            SubscriptionAggregate expiredSub = SubscriptionAggregate.builder()
                    .id(103L)
                    .customer(CustomerReference.company(501L))
                    .planId(1L)
                    .status(SubscriptionStatus.EXPIRED)
                    .billingPeriod(BillingPeriod.of(now.minusMonths(2), now.minusMonths(1)))
                    .currentPrice(Money.of(4999, "INR"))
                    .build();

            assertThatThrownBy(() -> expiredSub.activate(now))
                    .isInstanceOf(SubscriptionLifecycleException.class)
                    .hasMessageContaining("Cannot activate a terminated subscription");
        }

        @Test
        @DisplayName("Cancel Immediate: Sets CANCELED, records canceledAt, autoRenew=false, and registers event")
        void testCancelImmediate() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(104L, 501L, true, SubscriptionStatus.ACTIVE);

            sub.cancel("Switching to competitor", true, now);

            assertEquals(SubscriptionStatus.CANCELED, sub.getStatus());
            assertEquals(now, sub.getCanceledAt());
            assertEquals("Switching to competitor", sub.getCancellationReason());
            assertFalse(sub.isAutoRenew());
            assertFalse(sub.isEntitled());

            assertThat(sub.getDomainEvents())
                    .hasSize(1)
                    .first()
                    .isInstanceOf(SubscriptionCanceledEvent.class);

            SubscriptionCanceledEvent event = (SubscriptionCanceledEvent) sub.getDomainEvents().get(0);
            assertTrue(event.isImmediate());
            assertEquals("104", event.getAggregateId());
        }

        @Test
        @DisplayName("Cancel Scheduled (End-of-Period): Sets CANCEL_SCHEDULED, retains entitlement, autoRenew=false")
        void testCancelScheduled() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(105L, 501L, true, SubscriptionStatus.ACTIVE);

            sub.cancel("Budget cut", false, now);

            assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, sub.getStatus());
            assertEquals(now, sub.getCanceledAt());
            assertEquals("Budget cut", sub.getCancellationReason());
            assertFalse(sub.isAutoRenew());
            assertTrue(sub.isEntitled(), "CANCEL_SCHEDULED must retain access until current period concludes");

            SubscriptionCanceledEvent event = (SubscriptionCanceledEvent) sub.getDomainEvents().get(0);
            assertFalse(event.isImmediate());
        }

        @Test
        @DisplayName("Renewal: Advances billing period, updates price, preserves active status, registers event")
        void testRenewAggregate() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(106L, 501L, true, SubscriptionStatus.ACTIVE);
            BillingPeriod nextPeriod = BillingPeriod.of(now.plusMonths(1), now.plusMonths(2));
            Money renewalPrice = Money.of(BigDecimal.valueOf(5499), "INR");

            sub.renew(nextPeriod, renewalPrice);

            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
            assertEquals(nextPeriod, sub.getBillingPeriod());
            assertEquals(renewalPrice, sub.getCurrentPrice());
            assertEquals("PAID", sub.getPaymentStatus());
            assertEquals(0, sub.getRetryCount());

            assertThat(sub.getDomainEvents())
                    .hasSize(1)
                    .first()
                    .isInstanceOf(SubscriptionRenewedEvent.class);

            SubscriptionRenewedEvent event = (SubscriptionRenewedEvent) sub.getDomainEvents().get(0);
            assertEquals(nextPeriod, event.getNewPeriod());
            assertEquals(renewalPrice, event.getRenewalPrice());
        }

        @Test
        @DisplayName("Renewal Rejection: Cannot renew before current period ends")
        void testRenewalRejectionWhenNonSucceedingPeriod() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(107L, 501L, true, SubscriptionStatus.ACTIVE);
            BillingPeriod invalidPeriod = BillingPeriod.of(now.minusDays(5), now.plusDays(25));

            assertThatThrownBy(() -> sub.renew(invalidPeriod, Money.of(4999, "INR")))
                    .isInstanceOf(InvalidDomainInvariantException.class)
                    .hasMessageContaining("Renewal period must succeed");
        }

        @Test
        @DisplayName("Payment Failure Tracking: Within grace period -> IN_GRACE_PERIOD; after grace period -> PAST_DUE")
        void testPaymentFailureTracking() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(108L, 501L, true, SubscriptionStatus.ACTIVE);
            LocalDateTime futureGrace = LocalDateTime.now().plusDays(7);

            // 1. First failure within grace window
            sub.recordPaymentFailure("Card expired", futureGrace);
            assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, sub.getStatus());
            assertEquals("FAILED", sub.getPaymentStatus());
            assertEquals(1, sub.getRetryCount());
            assertTrue(sub.isEntitled(), "Customer remains entitled during active grace period");

            // 2. Second failure when grace period already elapsed
            LocalDateTime pastGrace = LocalDateTime.now().minusDays(1);
            sub.recordPaymentFailure("Card expired again", pastGrace);
            assertEquals(SubscriptionStatus.PAST_DUE, sub.getStatus());
            assertEquals(2, sub.getRetryCount());
            assertFalse(sub.isEntitled(), "Customer is not entitled once past due");
        }

        @Test
        @DisplayName("Payment Recovery: recordPaymentSuccess restores ACTIVE status and clears dunning fields")
        void testPaymentRecovery() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(109L, 501L, true, SubscriptionStatus.PAST_DUE);
            sub.recordPaymentFailure("Bank decline", LocalDateTime.now().minusDays(1));
            assertEquals(SubscriptionStatus.PAST_DUE, sub.getStatus());

            sub.recordPaymentSuccess();

            assertEquals(SubscriptionStatus.ACTIVE, sub.getStatus());
            assertEquals("PAID", sub.getPaymentStatus());
            assertEquals(0, sub.getRetryCount());
            assertNull(sub.getGracePeriodEndDate());
            assertTrue(sub.isEntitled());
        }

        @Test
        @DisplayName("Expiration: Terminal transition to EXPIRED, disabling auto-renew")
        void testExpiration() {
            SubscriptionAggregate sub = SubscriptionTestFixtures.createSampleAggregate(110L, 501L, true, SubscriptionStatus.ACTIVE);

            sub.expire(now);

            assertEquals(SubscriptionStatus.EXPIRED, sub.getStatus());
            assertFalse(sub.isAutoRenew());
            assertFalse(sub.isEntitled());
        }

        @Test
        @DisplayName("Invariant: Incomplete or negative price throws InvalidDomainInvariantException")
        void testAggregateInvariants() {
            assertThatThrownBy(() -> SubscriptionAggregate.builder()
                    .customer(CustomerReference.company(501L))
                    .planId(1L)
                    .billingPeriod(BillingPeriod.of(now, now.plusMonths(1)))
                    .currentPrice(Money.of(BigDecimal.valueOf(-100), "INR"))
                    .build())
                    .isInstanceOf(InvalidDomainInvariantException.class)
                    .hasMessageContaining("Monetary amount cannot be negative");

            assertThatThrownBy(() -> SubscriptionAggregate.builder()
                    .customer(null)
                    .planId(1L)
                    .billingPeriod(BillingPeriod.of(now, now.plusMonths(1)))
                    .currentPrice(Money.of(1000, "INR"))
                    .build())
                    .isInstanceOf(InvalidDomainInvariantException.class)
                    .hasMessageContaining("valid CustomerReference");
        }
    }
}
