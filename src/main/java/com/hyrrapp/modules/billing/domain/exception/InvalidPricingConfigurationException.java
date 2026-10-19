package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when a price configuration violates financial invariants, precision bounds, or domain rules.
 */
public class InvalidPricingConfigurationException extends RuntimeException {

    public InvalidPricingConfigurationException(String message) {
        super(message);
    }

    public InvalidPricingConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
