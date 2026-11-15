package com.hyrrapp.modules.jobs.responsiveness.enums;

public enum CommitmentDurationUnit {
    HOURS("hours", 1.0 / 24.0),
    BUSINESS_DAYS("business days", 1.0),
    CALENDAR_DAYS("days", 1.0);

    private final String displayName;
    private final double calendarDaysFactor;

    CommitmentDurationUnit(String displayName, double calendarDaysFactor) {
        this.displayName = displayName;
        this.calendarDaysFactor = calendarDaysFactor;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double toApproximateCalendarDays(int value) {
        if (this == BUSINESS_DAYS) {
            // Roughly 5 business days ~ 7 calendar days
            return value * (7.0 / 5.0);
        }
        return value * calendarDaysFactor;
    }

    public String format(int value) {
        if (value == 1) {
            return switch (this) {
                case HOURS -> "1 hour";
                case BUSINESS_DAYS -> "1 business day";
                case CALENDAR_DAYS -> "1 day";
            };
        }
        return value + " " + displayName;
    }
}

