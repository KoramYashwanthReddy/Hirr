package com.hyrrapp.modules.jobs.quality;

/**
 * Categorical status for job posting data completeness (Module 14).
 * Evaluates field coverage without conflating optional undisclosed values with invalid data.
 */
public enum JobCompletenessStatus {
    /**
     * All required, conditional, and recommended candidate-facing fields are present and valid.
     */
    COMPLETE,

    /**
     * Core mandatory fields exist, but optional or recommended attributes are missing.
     */
    PARTIALLY_COMPLETE,

    /**
     * One or more critical mandatory fields (e.g. title, description, company association) are missing or invalid.
     */
    INCOMPLETE,

    /**
     * Input structure or record state prevents deterministic evaluation.
     */
    UNEVALUABLE
}

