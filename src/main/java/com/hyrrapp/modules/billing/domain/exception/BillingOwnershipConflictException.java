package com.hyrrapp.modules.billing.domain.exception;

public class BillingOwnershipConflictException extends RuntimeException {
    public BillingOwnershipConflictException(String message) {
        super(message);
    }
}
