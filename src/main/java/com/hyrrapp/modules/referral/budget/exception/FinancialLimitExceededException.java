package com.hyrrapp.modules.referral.budget.exception;

import com.hyrrapp.common.exception.BadRequestException;

import java.math.BigDecimal;

public class FinancialLimitExceededException extends BadRequestException {

    private final String limitType;
    private final BigDecimal attemptedAmount;
    private final BigDecimal limitAmount;
    private final String currency;

    public FinancialLimitExceededException(String limitType, BigDecimal attemptedAmount, BigDecimal limitAmount, String currency, String message) {
        super(message);
        this.limitType = limitType;
        this.attemptedAmount = attemptedAmount;
        this.limitAmount = limitAmount;
        this.currency = currency;
    }

    public String getLimitType() {
        return limitType;
    }

    public BigDecimal getAttemptedAmount() {
        return attemptedAmount;
    }

    public BigDecimal getLimitAmount() {
        return limitAmount;
    }

    public String getCurrency() {
        return currency;
    }
}

