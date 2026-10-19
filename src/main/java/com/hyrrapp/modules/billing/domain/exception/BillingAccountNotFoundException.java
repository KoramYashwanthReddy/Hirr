package com.hyrrapp.modules.billing.domain.exception;

public class BillingAccountNotFoundException extends RuntimeException {
    public BillingAccountNotFoundException(String message) {
        super(message);
    }

    public BillingAccountNotFoundException(Long accountId) {
        super("Billing account not found: " + accountId);
    }
}
