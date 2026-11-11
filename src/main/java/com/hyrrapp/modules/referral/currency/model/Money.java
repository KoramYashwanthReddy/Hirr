package com.hyrrapp.modules.referral.currency.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.referral.currency.exception.IncompatibleCurrencyException;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable canonical Value Object representing monetary values with exact decimal precision and currency.
 * <p>
 * Strictly enforces currency identity across all arithmetic and comparison operations.
 */
public final class Money implements Serializable, Comparable<Money> {

    private static final long serialVersionUID = 1L;

    public static final String DEFAULT_CURRENCY = "USD";
    public static final RoundingMode DEFAULT_ROUNDING = RoundingMode.HALF_UP;

    private final BigDecimal amount;
    private final String currency;

    @JsonCreator
    public Money(
            @JsonProperty("amount") BigDecimal amount,
            @JsonProperty("currency") String currency
    ) {
        if (amount == null) {
            throw new IllegalArgumentException("Monetary amount cannot be null");
        }
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency code cannot be null or blank");
        }
        String normalizedCurr = currency.trim().toUpperCase();
        if (normalizedCurr.length() != 3) {
            throw new IllegalArgumentException("Currency code must be a valid 3-letter ISO-4217 code: " + currency);
        }
        this.amount = amount;
        this.currency = normalizedCurr;
    }

    public static Money of(BigDecimal amount, String currency) {
        return new Money(amount, currency);
    }

    public static Money of(String amountStr, String currency) {
        if (amountStr == null || amountStr.isBlank()) {
            throw new IllegalArgumentException("Amount string cannot be null or blank");
        }
        return new Money(new BigDecimal(amountStr.trim()), currency);
    }

    public static Money of(long amount, String currency) {
        return new Money(BigDecimal.valueOf(amount), currency);
    }

    public static Money of(BigDecimal amount, String currency, int scale, RoundingMode roundingMode) {
        if (amount == null) {
            throw new IllegalArgumentException("Monetary amount cannot be null");
        }
        return new Money(amount.setScale(scale, roundingMode), currency);
    }

    public static Money zero(String currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    public static Money zero() {
        return new Money(BigDecimal.ZERO, DEFAULT_CURRENCY);
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public Money add(Money other) {
        assertSameCurrency(other, "addition");
        return new Money(this.amount.add(other.amount), this.currency);
    }

    public Money subtract(Money other) {
        assertSameCurrency(other, "subtraction");
        return new Money(this.amount.subtract(other.amount), this.currency);
    }

    public Money subtractNonNegative(Money other) {
        assertSameCurrency(other, "subtraction (non-negative)");
        if (this.amount.compareTo(other.amount) < 0) {
            throw new IllegalArgumentException(String.format("Cannot subtract %s from %s: result would be negative (%s)",
                    other, this, this.amount.subtract(other.amount).toPlainString()));
        }
        return new Money(this.amount.subtract(other.amount), this.currency);
    }

    public Money multiply(BigDecimal multiplicand) {
        if (multiplicand == null) {
            throw new IllegalArgumentException("Multiplication factor cannot be null");
        }
        return new Money(this.amount.multiply(multiplicand), this.currency);
    }

    public Money multiply(BigDecimal multiplicand, int targetScale, RoundingMode roundingMode) {
        if (multiplicand == null) {
            throw new IllegalArgumentException("Multiplication factor cannot be null");
        }
        RoundingMode rm = roundingMode != null ? roundingMode : DEFAULT_ROUNDING;
        BigDecimal product = this.amount.multiply(multiplicand).setScale(targetScale, rm);
        return new Money(product, this.currency);
    }

    public Money multiply(int factor) {
        return multiply(BigDecimal.valueOf(factor));
    }

    public Money percentage(BigDecimal ratePercentage, int targetScale, RoundingMode roundingMode) {
        if (ratePercentage == null) {
            throw new IllegalArgumentException("Rate percentage cannot be null");
        }
        RoundingMode rm = roundingMode != null ? roundingMode : DEFAULT_ROUNDING;
        BigDecimal result = this.amount.multiply(ratePercentage)
                .divide(BigDecimal.valueOf(100), targetScale, rm);
        return new Money(result, this.currency);
    }

    public Money withScale(int targetScale, RoundingMode roundingMode) {
        RoundingMode rm = roundingMode != null ? roundingMode : DEFAULT_ROUNDING;
        return new Money(this.amount.setScale(targetScale, rm), this.currency);
    }

    public Money negate() {
        return new Money(this.amount.negate(), this.currency);
    }

    public Money abs() {
        return new Money(this.amount.abs(), this.currency);
    }

    public boolean isZero() {
        return amount.compareTo(BigDecimal.ZERO) == 0;
    }

    public boolean isPositive() {
        return amount.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isNegative() {
        return amount.compareTo(BigDecimal.ZERO) < 0;
    }

    public boolean isGreaterThan(Money other) {
        assertSameCurrency(other, "comparison");
        return this.amount.compareTo(other.amount) > 0;
    }

    public boolean isGreaterThanOrEqual(Money other) {
        assertSameCurrency(other, "comparison");
        return this.amount.compareTo(other.amount) >= 0;
    }

    public boolean isLessThan(Money other) {
        assertSameCurrency(other, "comparison");
        return this.amount.compareTo(other.amount) < 0;
    }

    public boolean isLessThanOrEqual(Money other) {
        assertSameCurrency(other, "comparison");
        return this.amount.compareTo(other.amount) <= 0;
    }

    public void assertSameCurrency(Money other, String operation) {
        if (other == null) {
            throw new IllegalArgumentException("Cannot perform " + operation + " with null Money");
        }
        if (!this.currency.equalsIgnoreCase(other.currency)) {
            throw new IncompatibleCurrencyException(this.currency, other.currency, operation);
        }
    }

    @Override
    public int compareTo(Money other) {
        assertSameCurrency(other, "comparison");
        return this.amount.compareTo(other.amount);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Money money = (Money) o;
        return amount.compareTo(money.amount) == 0 && Objects.equals(currency, money.currency);
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount.stripTrailingZeros(), currency);
    }

    @Override
    public String toString() {
        return currency + " " + amount.toPlainString();
    }
}

