package com.hyrrapp.modules.jobs.quality;

/**
 * Categorical status for job posting information freshness (Module 14).
 * Distinguishes information freshness from job lifecycle and availability.
 */
public enum JobFreshnessStatus {
    /**
     * Information is confirmed or updated within the active freshness policy threshold.
     */
    FRESH,

    /**
     * Evidence age exceeds the active freshness policy threshold.
     */
    STALE,

    /**
     * Sufficient authoritative evidence or timestamp is missing.
     */
    UNKNOWN,

    /**
     * Freshness evaluation is not applicable (e.g. non-discoverable draft or archived states).
     */
    NOT_APPLICABLE
}

