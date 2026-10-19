package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidBillingIntervalException;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.io.Serializable;

/**
 * Value object representing an validated, approved billing interval configuration.
 */
@Getter
@EqualsAndHashCode
@ToString
public final class BillingScheduleConfiguration implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int MAX_DAY_COUNT = 365;
    public static final int MAX_WEEK_COUNT = 52;
    public static final int MAX_MONTH_COUNT = 24;
    public static final int MAX_YEAR_COUNT = 5;

    private final BillingIntervalUnit unit;
    private final int count;

    private BillingScheduleConfiguration(BillingIntervalUnit unit, int count) {
        if (unit == null) {
            throw new InvalidBillingIntervalException("Billing interval unit cannot be null for recurring intervals");
        }
        if (count <= 0) {
            throw new InvalidBillingIntervalException("Billing interval count must be positive. Provided: " + count);
        }

        validateIntervalLimits(unit, count);

        this.unit = unit;
        this.count = count;
    }

    public static BillingScheduleConfiguration of(BillingIntervalUnit unit, int count) {
        return new BillingScheduleConfiguration(unit, count);
    }

    public static BillingScheduleConfiguration from(BillingInterval interval) {
        if (interval == null || interval == BillingInterval.ONE_TIME) {
            throw new InvalidBillingIntervalException("Cannot create recurring schedule configuration from ONE_TIME interval");
        }
        return new BillingScheduleConfiguration(interval.getUnit(), interval.getCount());
    }

    public static BillingScheduleConfiguration monthly() {
        return new BillingScheduleConfiguration(BillingIntervalUnit.MONTH, 1);
    }

    public static BillingScheduleConfiguration quarterly() {
        return new BillingScheduleConfiguration(BillingIntervalUnit.MONTH, 3);
    }

    public static BillingScheduleConfiguration semiAnnual() {
        return new BillingScheduleConfiguration(BillingIntervalUnit.MONTH, 6);
    }

    public static BillingScheduleConfiguration annual() {
        return new BillingScheduleConfiguration(BillingIntervalUnit.YEAR, 1);
    }

    public static BillingScheduleConfiguration weekly() {
        return new BillingScheduleConfiguration(BillingIntervalUnit.WEEK, 1);
    }

    public static BillingScheduleConfiguration biweekly() {
        return new BillingScheduleConfiguration(BillingIntervalUnit.WEEK, 2);
    }

    public static BillingScheduleConfiguration daily() {
        return new BillingScheduleConfiguration(BillingIntervalUnit.DAY, 1);
    }

    public BillingInterval toLegacyBillingInterval() {
        return BillingInterval.from(this.unit, this.count);
    }

    private static void validateIntervalLimits(BillingIntervalUnit unit, int count) {
        switch (unit) {
            case DAY -> {
                if (count > MAX_DAY_COUNT) {
                    throw new InvalidBillingIntervalException("Day interval count exceeds limit of " + MAX_DAY_COUNT + ": " + count);
                }
            }
            case WEEK -> {
                if (count > MAX_WEEK_COUNT) {
                    throw new InvalidBillingIntervalException("Week interval count exceeds limit of " + MAX_WEEK_COUNT + ": " + count);
                }
            }
            case MONTH -> {
                if (count > MAX_MONTH_COUNT) {
                    throw new InvalidBillingIntervalException("Month interval count exceeds limit of " + MAX_MONTH_COUNT + ": " + count);
                }
            }
            case YEAR -> {
                if (count > MAX_YEAR_COUNT) {
                    throw new InvalidBillingIntervalException("Year interval count exceeds limit of " + MAX_YEAR_COUNT + ": " + count);
                }
            }
        }
    }
}
