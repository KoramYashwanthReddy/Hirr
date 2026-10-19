package com.hyrrapp.modules.billing.entity;

import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;

public enum BillingInterval {
    DAILY(BillingIntervalUnit.DAY, 1),
    WEEKLY(BillingIntervalUnit.WEEK, 1),
    BIWEEKLY(BillingIntervalUnit.WEEK, 2),
    MONTHLY(BillingIntervalUnit.MONTH, 1),
    QUARTERLY(BillingIntervalUnit.MONTH, 3),
    SEMI_ANNUAL(BillingIntervalUnit.MONTH, 6),
    ANNUAL(BillingIntervalUnit.YEAR, 1),
    BIENNIAL(BillingIntervalUnit.YEAR, 2),
    ONE_TIME(null, 0);

    private final BillingIntervalUnit unit;
    private final int count;

    BillingInterval(BillingIntervalUnit unit, int count) {
        this.unit = unit;
        this.count = count;
    }

    public BillingIntervalUnit getUnit() {
        return unit;
    }

    public int getCount() {
        return count;
    }

    public boolean isRecurring() {
        return this != ONE_TIME;
    }

    public static BillingInterval from(BillingIntervalUnit unit, int count) {
        if (unit == null || count <= 0) {
            return ONE_TIME;
        }
        for (BillingInterval interval : values()) {
            if (interval.unit == unit && interval.count == count) {
                return interval;
            }
        }
        // Fallback for MONTH with 12 to ANNUAL
        if (unit == BillingIntervalUnit.MONTH && count == 12) {
            return ANNUAL;
        }
        return null;
    }
}
