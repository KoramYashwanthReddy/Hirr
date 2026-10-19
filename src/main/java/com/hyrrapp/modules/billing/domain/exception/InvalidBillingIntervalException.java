package com.hyrrapp.modules.billing.domain.exception;

public class InvalidBillingIntervalException extends RuntimeException {
    public InvalidBillingIntervalException(String message) {
        super(message);
    }
}
