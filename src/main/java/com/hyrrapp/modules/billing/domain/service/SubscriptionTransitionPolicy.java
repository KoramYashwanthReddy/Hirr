package com.hyrrapp.modules.billing.domain.service;

import com.hyrrapp.modules.billing.domain.exception.InvalidSubscriptionTransitionException;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Authoritative Domain Policy defining the subscription state machine, permitted state transitions,
 * terminal states, and entitlement boundaries.
 */
@Component
public class SubscriptionTransitionPolicy {

    private static final Map<SubscriptionStatus, Set<SubscriptionStatus>> PERMITTED_TRANSITIONS = new EnumMap<>(SubscriptionStatus.class);

    private static final Set<SubscriptionStatus> TERMINAL_STATES = Set.of(
            SubscriptionStatus.CANCELED,
            SubscriptionStatus.EXPIRED
    );

    private static final Set<SubscriptionStatus> ENTITLED_STATES = Set.of(
            SubscriptionStatus.ACTIVE,
            SubscriptionStatus.TRIALING,
            SubscriptionStatus.CANCEL_SCHEDULED,
            SubscriptionStatus.IN_GRACE_PERIOD
    );

    private static final Set<SubscriptionStatus> BILLABLE_STATES = Set.of(
            SubscriptionStatus.ACTIVE,
            SubscriptionStatus.IN_GRACE_PERIOD,
            SubscriptionStatus.PAST_DUE
    );

    static {
        // INCOMPLETE: Initial checkout/order creation pending payment or trial activation
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.INCOMPLETE, EnumSet.of(
                SubscriptionStatus.ACTIVE,
                SubscriptionStatus.TRIALING,
                SubscriptionStatus.CANCELED,
                SubscriptionStatus.EXPIRED
        ));

        // TRIALING: Active free trial
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.TRIALING, EnumSet.of(
                SubscriptionStatus.ACTIVE,           // Trial conversion upon payment
                SubscriptionStatus.CANCEL_SCHEDULED, // Scheduled cancellation at trial end
                SubscriptionStatus.CANCELED,         // Immediate cancellation during trial
                SubscriptionStatus.EXPIRED           // Trial ended without conversion
        ));

        // ACTIVE: Normal paid subscription in good standing
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.ACTIVE, EnumSet.of(
                SubscriptionStatus.ACTIVE,           // Plan change / renewal
                SubscriptionStatus.IN_GRACE_PERIOD,  // Renewal payment failed, grace period started
                SubscriptionStatus.PAST_DUE,         // Renewal payment failed without grace
                SubscriptionStatus.CANCEL_SCHEDULED, // Customer scheduled cancellation at period end
                SubscriptionStatus.CANCELED,         // Immediate cancellation or administrative termination
                SubscriptionStatus.EXPIRED,          // Natural expiration when auto-renew disabled
                SubscriptionStatus.SUSPENDED         // Administrative or fraud hold
        ));

        // IN_GRACE_PERIOD: Temporary entitlement during payment dunning window
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.IN_GRACE_PERIOD, EnumSet.of(
                SubscriptionStatus.ACTIVE,           // Payment recovered successfully
                SubscriptionStatus.PAST_DUE,         // Grace period expired or max retries reached
                SubscriptionStatus.CANCEL_SCHEDULED, // Scheduled cancellation requested
                SubscriptionStatus.CANCELED,         // Immediate cancellation requested
                SubscriptionStatus.EXPIRED           // Expiration reached
        ));

        // PAST_DUE: Unpaid after grace period or failed retries; access restricted
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.PAST_DUE, EnumSet.of(
                SubscriptionStatus.ACTIVE,           // Outstanding balance settled / payment recovered
                SubscriptionStatus.CANCELED,         // Written off / cancelled by admin or user
                SubscriptionStatus.EXPIRED           // Retention window elapsed
        ));

        // CANCEL_SCHEDULED: Paid period active, will terminate at nextBillingDate
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.CANCEL_SCHEDULED, EnumSet.of(
                SubscriptionStatus.ACTIVE,           // Customer revokes cancellation / resumes subscription
                SubscriptionStatus.CANCELED,         // Immediate cancellation forced before period end
                SubscriptionStatus.EXPIRED           // Period ended, terminal expiration completed
        ));

        // SUSPENDED: Administrative hold placed on subscription
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.SUSPENDED, EnumSet.of(
                SubscriptionStatus.ACTIVE,           // Hold lifted
                SubscriptionStatus.CANCELED          // Termination confirmed
        ));

        // Terminal States: CANCELED and EXPIRED cannot transition to any other status
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.CANCELED, Collections.emptySet());
        PERMITTED_TRANSITIONS.put(SubscriptionStatus.EXPIRED, Collections.emptySet());
    }

    /**
     * Checks if the transition from current to target status is permitted.
     */
    public boolean isPermitted(SubscriptionStatus from, SubscriptionStatus to) {
        if (from == null || to == null) {
            return false;
        }
        if (from == to && from == SubscriptionStatus.ACTIVE) {
            return true; // Self-transition allowed for ACTIVE (plan updates, renewals)
        }
        Set<SubscriptionStatus> allowedTargets = PERMITTED_TRANSITIONS.getOrDefault(from, Collections.emptySet());
        return allowedTargets.contains(to);
    }

    /**
     * Validates that the transition is permitted, throwing InvalidSubscriptionTransitionException if not.
     */
    public void assertTransitionPermitted(Long subscriptionId, SubscriptionStatus from, SubscriptionStatus to) {
        if (!isPermitted(from, to)) {
            String rationale = isTerminal(from)
                    ? "Subscription is in terminal state " + from + " and cannot be reactivated directly; a new subscription order is required."
                    : "No direct transition path exists from " + from + " to " + to;
            throw new InvalidSubscriptionTransitionException(subscriptionId, from, to, rationale);
        }
    }

    /**
     * Returns the set of valid next states from the given status.
     */
    public Set<SubscriptionStatus> getPermittedNextStates(SubscriptionStatus current) {
        if (current == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(PERMITTED_TRANSITIONS.getOrDefault(current, Collections.emptySet()));
    }

    /**
     * Returns true if the status is a terminal state.
     */
    public boolean isTerminal(SubscriptionStatus status) {
        return status != null && TERMINAL_STATES.contains(status);
    }

    /**
     * Returns true if the status permits access to paid entitlements and features.
     */
    public boolean isEntitled(SubscriptionStatus status) {
        return status != null && ENTITLED_STATES.contains(status);
    }

    /**
     * Returns true if the subscription can be billed for renewals.
     */
    public boolean canBeBilled(SubscriptionStatus status) {
        return status != null && BILLABLE_STATES.contains(status);
    }

    /**
     * Returns a human-readable description of a status.
     */
    public String getStatusDescription(SubscriptionStatus status) {
        if (status == null) return "Unknown";
        return switch (status) {
            case INCOMPLETE -> "Setup or initial payment pending";
            case TRIALING -> "Active free trial period";
            case ACTIVE -> "Active in good standing with full entitlement";
            case IN_GRACE_PERIOD -> "Payment failed; in temporary grace period with continued entitlement";
            case PAST_DUE -> "Payment failed; grace period expired without recovery";
            case CANCEL_SCHEDULED -> "Cancellation requested; active until current period ends";
            case CANCELED -> "Terminated and closed; non-renewable";
            case EXPIRED -> "Concluded without renewal; non-renewable";
            case SUSPENDED -> "Administratively held or frozen";
        };
    }
}
