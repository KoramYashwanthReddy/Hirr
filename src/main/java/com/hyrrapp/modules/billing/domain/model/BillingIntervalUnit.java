package com.hyrrapp.modules.billing.domain.model;

/**
 * Standard units of measurement for flexible billing intervals in HirrApp.
 */
public enum BillingIntervalUnit {
    DAY,
    WEEK,
    MONTH,
    YEAR;

    public boolean isCalendarMonthBased() {
        return this == MONTH || this == YEAR;
    }
}
