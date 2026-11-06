package com.hyrrapp.modules.resumeintelligence.timeline.enums;

/**
 * Calculation resolution status for individual roles within an employment timeline.
 */
public enum TimelineCalculationStatus {
    CALCULATED,
    PARTIALLY_CALCULATED,
    MISSING_DATE,
    AMBIGUOUS_DATE,
    INVALID_DATE,
    INVALID_RANGE,
    INSUFFICIENT_PRECISION,
    UNRESOLVED_CURRENT_STATUS
}

