package com.hyrrapp.modules.billing.domain.exception;

import java.math.BigDecimal;

/**
 * Thrown when an immediate plan upgrade has a positive net amount due but verified
 * payment confirmation is missing or invalid (enforcing the Zero Fake Payments rule).
 */
public class PlanChangePaymentRequiredException extends RuntimeException {

    private final BigDecimal amountDue;
    private final String currency;

    public PlanChangePaymentRequiredException(String message) {
        super(message);
        this.amountDue = BigDecimal.ZERO;
        this.currency = "INR";
    }

    public PlanChangePaymentRequiredException(String message, BigDecimal amountDue, String currency) {
        super(message);
        this.amountDue = amountDue;
        this.currency = currency;
    }

    public BigDecimal getAmountDue() {
        return amountDue;
    }

    public String getCurrency() {
        return currency;
    }
}
