package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when an unsupported or invalid currency code is requested for pricing.
 */
public class UnsupportedCurrencyException extends RuntimeException {

    public UnsupportedCurrencyException(String currency) {
        super(String.format("Unsupported currency code: '%s'. Supported currencies include INR, USD, EUR, GBP.", currency));
    }
}
