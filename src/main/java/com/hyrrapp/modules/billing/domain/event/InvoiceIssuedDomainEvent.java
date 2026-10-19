package com.hyrrapp.modules.billing.domain.event;

import com.hyrrapp.modules.billing.domain.model.CustomerReference;
import com.hyrrapp.modules.billing.domain.model.Money;

public class InvoiceIssuedDomainEvent extends SubscriptionDomainEvent {

    private final String invoiceNumber;
    private final CustomerReference customer;
    private final Money totalAmount;

    public InvoiceIssuedDomainEvent(Long invoiceId, String invoiceNumber, CustomerReference customer, Money totalAmount) {
        super("Invoice", String.valueOf(invoiceId));
        this.invoiceNumber = invoiceNumber;
        this.customer = customer;
        this.totalAmount = totalAmount;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public CustomerReference getCustomer() {
        return customer;
    }

    public Money getTotalAmount() {
        return totalAmount;
    }
}
