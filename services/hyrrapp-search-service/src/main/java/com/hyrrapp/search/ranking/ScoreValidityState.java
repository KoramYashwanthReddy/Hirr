package com.hyrrapp.search.ranking;

/**
 * Classification of a candidate's raw retrieval score after validation (Module 25).
 */
public enum ScoreValidityState {

    /**
     * Finite, non-negative score within the configured upper bound.
     */
    VALID,

    /**
     * Finite positive score that exceeded {@code maxBoundedScore} and was safely clamped.
     */
    CLAMPED_UPPER_BOUND,

    /**
     * Score was null (for example, when sorting by a non-relevance field).
     */
    MISSING,

    /**
     * Score was NaN, positive infinity, or negative infinity.
     */
    INVALID_NON_FINITE,

    /**
     * Score was strictly negative (< 0.0).
     */
    INVALID_NEGATIVE
}

