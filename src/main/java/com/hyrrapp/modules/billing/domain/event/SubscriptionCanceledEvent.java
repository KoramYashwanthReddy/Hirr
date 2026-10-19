package com.hyrrapp.modules.billing.domain.event;

public class SubscriptionCanceledEvent extends SubscriptionDomainEvent {

    private final String cancellationReason;
    private final boolean immediate;

    public SubscriptionCanceledEvent(Long subscriptionId, String cancellationReason, boolean immediate) {
        super("Subscription", String.valueOf(subscriptionId));
        this.cancellationReason = cancellationReason;
        this.immediate = immediate;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public boolean isImmediate() {
        return immediate;
    }
}
