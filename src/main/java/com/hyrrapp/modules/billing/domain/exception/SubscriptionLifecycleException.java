package com.hyrrapp.modules.billing.domain.exception;

public class SubscriptionLifecycleException extends InvalidDomainInvariantException {
    public SubscriptionLifecycleException(String message) {
        super(message);
    }
}
