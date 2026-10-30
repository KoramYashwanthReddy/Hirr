package com.hyrrapp.modules.candidate.analytics.dto;

public enum AnalyticsTimeWindow {
    LAST_30_DAYS(30),
    LAST_90_DAYS(90),
    LAST_6_MONTHS(180),
    LAST_YEAR(365),
    ALL_TIME(-1),
    CUSTOM(0);

    private final int days;

    AnalyticsTimeWindow(int days) {
        this.days = days;
    }

    public int getDays() {
        return days;
    }
}

