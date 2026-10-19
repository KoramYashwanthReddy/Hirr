package com.hyrrapp.modules.recommendation.analytics.model;

import java.time.LocalDateTime;

/**
 * Standard observation time windows for recommendation quality and performance analytics.
 */
public enum MetricTimeWindow {
    LAST_24_HOURS,
    LAST_7_DAYS,
    LAST_30_DAYS,
    LAST_90_DAYS,
    CUSTOM;

    /**
     * Resolves the start cutoff timestamp based on the selected time window.
     */
    public LocalDateTime resolveStartCutoff(LocalDateTime customStart) {
        LocalDateTime now = LocalDateTime.now();
        return switch (this) {
            case LAST_24_HOURS -> now.minusHours(24);
            case LAST_7_DAYS -> now.minusDays(7);
            case LAST_30_DAYS -> now.minusDays(30);
            case LAST_90_DAYS -> now.minusDays(90);
            case CUSTOM -> (customStart != null) ? customStart : now.minusDays(30);
        };
    }
}
