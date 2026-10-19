package com.hyrrapp.modules.billing.domain.exception;

public class InvalidPlanConfigurationException extends InvalidDomainInvariantException {
    public InvalidPlanConfigurationException(String message) {
        super(message);
    }
}
