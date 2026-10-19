package com.hyrrapp.modules.billing.domain.exception;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.Getter;

/**
 * Domain Exception thrown when an unauthorized or invalid subscription state transition is attempted.
 */
@Getter
public class InvalidSubscriptionTransitionException extends RuntimeException {

    private final Long subscriptionId;
    private final SubscriptionStatus currentStatus;
    private final SubscriptionStatus targetStatus;

    public InvalidSubscriptionTransitionException(Long subscriptionId, SubscriptionStatus currentStatus, SubscriptionStatus targetStatus, String reason) {
        super(String.format("Invalid lifecycle transition for subscription [%s]: cannot transition from %s to %s. Reason: %s",
                subscriptionId, currentStatus, targetStatus, reason));
        this.subscriptionId = subscriptionId;
        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
    }

    public InvalidSubscriptionTransitionException(SubscriptionStatus currentStatus, SubscriptionStatus targetStatus) {
        super(String.format("Illegal state transition from %s to %s", currentStatus, targetStatus));
        this.subscriptionId = null;
        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
    }
}
