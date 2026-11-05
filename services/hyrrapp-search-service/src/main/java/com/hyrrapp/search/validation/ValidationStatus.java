package com.hyrrapp.search.validation;

/**
 * Outcome status classification for validation runs and individual record evaluations.
 */
public enum ValidationStatus {
    /**
     * Record or domain passed all executed checks successfully.
     */
    VALID,

    /**
     * A concrete violation or inconsistency was established.
     */
    INVALID,

    /**
     * Evidence was insufficient to determine correctness (e.g. cluster offline, unresolvable version).
     */
    UNRESOLVED,

    /**
     * Record was outside approved scope or excluded by documented rule.
     */
    SKIPPED,

    /**
     * Validation could not be completed due to infrastructure or unexpected processing failure.
     */
    ERROR
}

