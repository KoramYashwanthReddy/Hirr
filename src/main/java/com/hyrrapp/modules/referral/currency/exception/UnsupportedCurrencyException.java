package com.hyrrapp.modules.referral.currency.exception;

import com.hyrrapp.common.exception.BadRequestException;

/**
 * Thrown when an invalid, unrecognized, or non-operational currency code is provided for referral financial operations.
 */
public class UnsupportedCurrencyException extends BadRequestException {

    private final String currency;

    public UnsupportedCurrencyException(String currency) {
        super(String.format("Unsupported currency code: '%s'. Supported operational currencies must be active ISO-4217 currencies registered in the platform.", currency));
        this.currency = currency;
    }

    public UnsupportedCurrencyException(String currency, String reason) {
        super(String.format("Unsupported currency code '%s': %s", currency, reason));
        this.currency = currency;
    }

    public String getCurrency() {
        return currency;
    }
}

