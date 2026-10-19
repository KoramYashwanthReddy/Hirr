package com.hyrrapp.modules.billing.domain.exception;

public class InvalidBillingAccountConfigurationException extends RuntimeException {
    public InvalidBillingAccountConfigurationException(String message) {
        super(message);
    }
}
