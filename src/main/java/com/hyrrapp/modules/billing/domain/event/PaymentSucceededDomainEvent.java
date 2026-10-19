package com.hyrrapp.modules.billing.domain.event;

import com.hyrrapp.modules.billing.domain.model.CustomerReference;
import com.hyrrapp.modules.billing.domain.model.Money;

public class PaymentSucceededDomainEvent extends SubscriptionDomainEvent {

    private final String transactionNo;
    private final CustomerReference customer;
    private final Money amount;
    private final String providerPaymentId;

    public PaymentSucceededDomainEvent(Long transactionId, String transactionNo, CustomerReference customer, Money amount, String providerPaymentId) {
        super("PaymentTransaction", String.valueOf(transactionId));
        this.transactionNo = transactionNo;
        this.customer = customer;
        this.amount = amount;
        this.providerPaymentId = providerPaymentId;
    }

    public String getTransactionNo() {
        return transactionNo;
    }

    public CustomerReference getCustomer() {
        return customer;
    }

    public Money getAmount() {
        return amount;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }
}
