package com.hyrrapp.modules.referral.currency.exception;

import com.hyrrapp.common.exception.BadRequestException;

import java.math.BigDecimal;

/**
 * Thrown when an authoritative input monetary amount specifies more fractional decimal digits
 * than permitted for the specified currency (e.g. 100.555 for USD or 500.5 for JPY).
 */
public class ExcessCurrencyPrecisionException extends BadRequestException {

    private final String currency;
    private final BigDecimal amount;
    private final int allowedPrecision;
    private final int actualScale;

    public ExcessCurrencyPrecisionException(String currency, BigDecimal amount, int allowedPrecision, int actualScale) {
        super(String.format("Excess currency precision: amount '%s' has %d fractional digits, but currency '%s' permits at most %d minor-unit decimal digits",
                amount != null ? amount.toPlainString() : "null", actualScale, currency, allowedPrecision));
        this.currency = currency;
        this.amount = amount;
        this.allowedPrecision = allowedPrecision;
        this.actualScale = actualScale;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public int getAllowedPrecision() {
        return allowedPrecision;
    }

    public int getActualScale() {
        return actualScale;
    }
}

