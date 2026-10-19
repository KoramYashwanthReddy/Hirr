package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when no valid price record can be resolved for a plan under the specified evaluation context.
 */
public class PriceNotFoundException extends RuntimeException {

    public PriceNotFoundException(String message) {
        super(message);
    }

    public PriceNotFoundException(Long planId, String currency) {
        super(String.format("No active price record found for plan ID %d with currency %s", planId, currency));
    }
}
