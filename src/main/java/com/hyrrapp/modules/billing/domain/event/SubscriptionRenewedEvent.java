package com.hyrrapp.modules.billing.domain.event;

import com.hyrrapp.modules.billing.domain.model.BillingPeriod;
import com.hyrrapp.modules.billing.domain.model.Money;

public class SubscriptionRenewedEvent extends SubscriptionDomainEvent {

    private final BillingPeriod newPeriod;
    private final Money renewalPrice;

    public SubscriptionRenewedEvent(Long subscriptionId, BillingPeriod newPeriod, Money renewalPrice) {
        super("Subscription", String.valueOf(subscriptionId));
        this.newPeriod = newPeriod;
        this.renewalPrice = renewalPrice;
    }

    public BillingPeriod getNewPeriod() {
        return newPeriod;
    }

    public Money getRenewalPrice() {
        return renewalPrice;
    }
}
