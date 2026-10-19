package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.exception.InvalidSubscriptionTransitionException;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 03: Subscription Transition Policy State Machine Tests")
class SubscriptionTransitionPolicyTest {

    private SubscriptionTransitionPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new SubscriptionTransitionPolicy();
    }

    @Test
    @DisplayName("INCOMPLETE: Permitted transitions to ACTIVE, TRIALING, CANCELED, EXPIRED")
    void testIncompletePermittedTransitions() {
        assertTrue(policy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.ACTIVE));
        assertTrue(policy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.TRIALING));
        assertTrue(policy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.CANCELED));
        assertTrue(policy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.EXPIRED));

        // Prohibited
        assertFalse(policy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.IN_GRACE_PERIOD));
        assertFalse(policy.isPermitted(SubscriptionStatus.INCOMPLETE, SubscriptionStatus.PAST_DUE));
    }

    @Test
    @DisplayName("TRIALING: Permitted transitions to ACTIVE, CANCEL_SCHEDULED, CANCELED, EXPIRED")
    void testTrialingPermittedTransitions() {
        assertTrue(policy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.ACTIVE));
        assertTrue(policy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.CANCEL_SCHEDULED));
        assertTrue(policy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.CANCELED));
        assertTrue(policy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.EXPIRED));

        // Prohibited: No grace period or past due directly from trialing without billing attempt
        assertFalse(policy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.IN_GRACE_PERIOD));
        assertFalse(policy.isPermitted(SubscriptionStatus.TRIALING, SubscriptionStatus.PAST_DUE));
    }

    @Test
    @DisplayName("ACTIVE: Permitted transitions to ACTIVE, IN_GRACE_PERIOD, PAST_DUE, CANCEL_SCHEDULED, CANCELED, EXPIRED, SUSPENDED")
    void testActivePermittedTransitions() {
        assertTrue(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.ACTIVE));
        assertTrue(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.IN_GRACE_PERIOD));
        assertTrue(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.PAST_DUE));
        assertTrue(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCEL_SCHEDULED));
        assertTrue(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCELED));
        assertTrue(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.EXPIRED));
        assertTrue(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.SUSPENDED));

        // Prohibited: Active cannot jump back to trialing or incomplete
        assertFalse(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.TRIALING));
        assertFalse(policy.isPermitted(SubscriptionStatus.ACTIVE, SubscriptionStatus.INCOMPLETE));
    }

    @Test
    @DisplayName("CANCEL_SCHEDULED: Can be revoked back to ACTIVE, or finalized to CANCELED / EXPIRED")
    void testCancelScheduledTransitions() {
        assertTrue(policy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.ACTIVE));
        assertTrue(policy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.CANCELED));
        assertTrue(policy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.EXPIRED));

        // Prohibited
        assertFalse(policy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.TRIALING));
        assertFalse(policy.isPermitted(SubscriptionStatus.CANCEL_SCHEDULED, SubscriptionStatus.IN_GRACE_PERIOD));
    }

    @Test
    @DisplayName("Terminal States: CANCELED and EXPIRED cannot transition to any other state")
    void testTerminalStatesCannotTransition() {
        assertTrue(policy.isTerminal(SubscriptionStatus.CANCELED));
        assertTrue(policy.isTerminal(SubscriptionStatus.EXPIRED));

        for (SubscriptionStatus target : SubscriptionStatus.values()) {
            assertFalse(policy.isPermitted(SubscriptionStatus.CANCELED, target), "CANCELED must not transition to " + target);
            assertFalse(policy.isPermitted(SubscriptionStatus.EXPIRED, target), "EXPIRED must not transition to " + target);

            assertThrows(InvalidSubscriptionTransitionException.class, () ->
                    policy.assertTransitionPermitted(100L, SubscriptionStatus.CANCELED, target));

            assertThrows(InvalidSubscriptionTransitionException.class, () ->
                    policy.assertTransitionPermitted(100L, SubscriptionStatus.EXPIRED, target));
        }
    }

    @Test
    @DisplayName("Entitlement Policy: Entitled vs Non-Entitled states")
    void testEntitlementPolicy() {
        assertTrue(policy.isEntitled(SubscriptionStatus.ACTIVE));
        assertTrue(policy.isEntitled(SubscriptionStatus.TRIALING));
        assertTrue(policy.isEntitled(SubscriptionStatus.CANCEL_SCHEDULED));
        assertTrue(policy.isEntitled(SubscriptionStatus.IN_GRACE_PERIOD));

        assertFalse(policy.isEntitled(SubscriptionStatus.PAST_DUE));
        assertFalse(policy.isEntitled(SubscriptionStatus.CANCELED));
        assertFalse(policy.isEntitled(SubscriptionStatus.EXPIRED));
        assertFalse(policy.isEntitled(SubscriptionStatus.INCOMPLETE));
        assertFalse(policy.isEntitled(SubscriptionStatus.SUSPENDED));
    }

    @Test
    @DisplayName("Billable Policy: Only billable states can be charged renewals")
    void testBillablePolicy() {
        assertTrue(policy.canBeBilled(SubscriptionStatus.ACTIVE));
        assertTrue(policy.canBeBilled(SubscriptionStatus.IN_GRACE_PERIOD));
        assertTrue(policy.canBeBilled(SubscriptionStatus.PAST_DUE));

        assertFalse(policy.canBeBilled(SubscriptionStatus.CANCELED));
        assertFalse(policy.canBeBilled(SubscriptionStatus.EXPIRED));
        assertFalse(policy.canBeBilled(SubscriptionStatus.SUSPENDED));
    }

    @Test
    @DisplayName("Permitted next states returns exact immutable set")
    void testPermittedNextStates() {
        Set<SubscriptionStatus> nextFromSuspended = policy.getPermittedNextStates(SubscriptionStatus.SUSPENDED);
        assertEquals(Set.of(SubscriptionStatus.ACTIVE, SubscriptionStatus.CANCELED), nextFromSuspended);
    }
}
