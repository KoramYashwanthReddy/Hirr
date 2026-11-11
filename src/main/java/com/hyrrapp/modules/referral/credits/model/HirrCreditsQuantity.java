package com.hyrrapp.modules.referral.credits.model;

import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable domain value object representing a quantity of Hirr Credits (Module 56 Sections 4 & 8).
 * Explicitly separated from ISO-4217 Money; never assumes 1 Hirr Credit == 1 currency unit.
 */
@Getter
@EqualsAndHashCode
public final class HirrCreditsQuantity implements Comparable<HirrCreditsQuantity> {

    public static final int CREDIT_SCALE = 2;
    public static final RoundingMode CREDIT_ROUNDING = RoundingMode.HALF_EVEN;
    public static final BigDecimal MAX_SINGLE_OPERATION_CREDITS = new BigDecimal("1000000.00");
    public static final HirrCreditsQuantity ZERO = new HirrCreditsQuantity(BigDecimal.ZERO.setScale(CREDIT_SCALE, CREDIT_ROUNDING));

    private static final Set<String> FORBIDDEN_CURRENCY_CODES = Set.of(
            "USD", "INR", "EUR", "GBP", "CAD", "AUD", "SGD", "JPY", "AED", "CHF"
    );

    private final BigDecimal credits;

    private HirrCreditsQuantity(BigDecimal credits) {
        this.credits = credits;
    }

    public static HirrCreditsQuantity of(BigDecimal rawCredits) {
        if (rawCredits == null) {
            throw new ReferralDomainException("ERR_CREDITS_NULL", "Hirr Credits quantity cannot be null");
        }
        if (rawCredits.scale() > CREDIT_SCALE && rawCredits.stripTrailingZeros().scale() > CREDIT_SCALE) {
            throw new ReferralDomainException("ERR_CREDITS_PRECISION_EXCEEDED",
                    "Hirr Credits quantity cannot exceed " + CREDIT_SCALE + " decimal places: " + rawCredits);
        }
        BigDecimal normalized = rawCredits.setScale(CREDIT_SCALE, CREDIT_ROUNDING);
        if (normalized.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReferralDomainException("ERR_CREDITS_NEGATIVE",
                    "Hirr Credits quantity cannot be negative: " + normalized);
        }
        if (normalized.compareTo(MAX_SINGLE_OPERATION_CREDITS) > 0) {
            throw new ReferralDomainException("ERR_CREDITS_EXCEEDS_MAX_BOUND",
                    "Hirr Credits quantity exceeds maximum single-operation bound (" + MAX_SINGLE_OPERATION_CREDITS + "): " + normalized);
        }
        return new HirrCreditsQuantity(normalized);
    }

    public static HirrCreditsQuantity ofPositive(BigDecimal rawCredits) {
        HirrCreditsQuantity qty = of(rawCredits);
        if (!qty.isPositive()) {
            throw new ReferralDomainException("ERR_CREDITS_MUST_BE_POSITIVE",
                    "Hirr Credits quantity must be strictly greater than zero");
        }
        return qty;
    }

    public static void assertUnitIsNotCurrencyCode(String unitLabel) {
        if (unitLabel == null || unitLabel.isBlank()) {
            return;
        }
        String normalized = unitLabel.trim().toUpperCase();
        if (FORBIDDEN_CURRENCY_CODES.contains(normalized) || normalized.startsWith("₹") || normalized.startsWith("$")) {
            throw new ReferralDomainException("ERR_MONETARY_CURRENCY_CONFLATION",
                    "Monetary currency code or symbol '" + unitLabel + "' cannot be used as a Hirr Credits unit. " +
                            "Hirr Credits are non-monetary platform units and are never equivalent to 1 currency unit.");
        }
    }

    public HirrCreditsQuantity add(HirrCreditsQuantity other) {
        Objects.requireNonNull(other, "Other HirrCreditsQuantity cannot be null");
        return of(this.credits.add(other.credits));
    }

    public HirrCreditsQuantity subtract(HirrCreditsQuantity other) {
        Objects.requireNonNull(other, "Other HirrCreditsQuantity cannot be null");
        BigDecimal diff = this.credits.subtract(other.credits);
        if (diff.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReferralDomainException("ERR_INSUFFICIENT_HIRR_CREDITS",
                    "Cannot subtract " + other.credits + " credits from " + this.credits + " without producing a negative balance");
        }
        return new HirrCreditsQuantity(diff.setScale(CREDIT_SCALE, CREDIT_ROUNDING));
    }

    public boolean isZero() {
        return this.credits.compareTo(BigDecimal.ZERO) == 0;
    }

    public boolean isPositive() {
        return this.credits.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean isGreaterThanOrEqual(HirrCreditsQuantity other) {
        Objects.requireNonNull(other, "Other HirrCreditsQuantity cannot be null");
        return this.credits.compareTo(other.credits) >= 0;
    }

    @Override
    public int compareTo(HirrCreditsQuantity other) {
        return this.credits.compareTo(other.credits);
    }

    @Override
    public String toString() {
        return credits.toPlainString() + " HIRR_CREDITS";
    }
}

