package com.hyrrapp.modules.billing.domain.event;

import com.hyrrapp.modules.billing.domain.model.CustomerReference;
import com.hyrrapp.modules.billing.domain.model.Money;

public class SubscriptionActivatedEvent extends SubscriptionDomainEvent {

    private final CustomerReference customer;
    private final Long planId;
    private final Money price;

    public SubscriptionActivatedEvent(Long subscriptionId, CustomerReference customer, Long planId, Money price) {
        super("Subscription", String.valueOf(subscriptionId));
        this.customer = customer;
        this.planId = planId;
        this.price = price;
    }

    public CustomerReference getCustomer() {
        return customer;
    }

    public Long getPlanId() {
        return planId;
    }

    public Money getPrice() {
        return price;
    }
}
