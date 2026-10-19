package com.hyrrapp.modules.billing.domain.exception;

import lombok.Getter;

/**
 * Domain Exception thrown when a concurrent modification or race condition conflicts with the requested lifecycle transition.
 */
@Getter
public class SubscriptionLifecycleConflictException extends RuntimeException {

    private final Long subscriptionId;

    public SubscriptionLifecycleConflictException(Long subscriptionId, String message) {
        super(String.format("Lifecycle conflict on subscription [%s]: %s", subscriptionId, message));
        this.subscriptionId = subscriptionId;
    }
}
