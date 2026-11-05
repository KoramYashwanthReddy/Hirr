package com.hyrrapp.search.backfill;

/**
 * Lifecycle execution states for HUSP historical data backfill runs and domain tasks.
 */
public enum BackfillRunStatus {
    NOT_STARTED,
    IN_PROGRESS,
    PAUSED,
    COMPLETED,
    COMPLETED_WITH_ERRORS,
    FAILED
}

