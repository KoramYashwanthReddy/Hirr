package com.hyrrapp.modules.referral.currency.exception;

import com.hyrrapp.common.exception.BadRequestException;

/**
 * Thrown when an operation attempts arithmetic or comparison across two disparate currencies.
 */
public class IncompatibleCurrencyException extends BadRequestException {

    private final String expectedCurrency;
    private final String actualCurrency;

    public IncompatibleCurrencyException(String expectedCurrency, String actualCurrency) {
        super(String.format("Incompatible currency mismatch: expected '%s' but encountered '%s'", expectedCurrency, actualCurrency));
        this.expectedCurrency = expectedCurrency;
        this.actualCurrency = actualCurrency;
    }

    public IncompatibleCurrencyException(String expectedCurrency, String actualCurrency, String context) {
        super(String.format("Incompatible currency mismatch during %s: expected '%s' but encountered '%s'", context, expectedCurrency, actualCurrency));
        this.expectedCurrency = expectedCurrency;
        this.actualCurrency = actualCurrency;
    }

    public String getExpectedCurrency() {
        return expectedCurrency;
    }

    public String getActualCurrency() {
        return actualCurrency;
    }
}

