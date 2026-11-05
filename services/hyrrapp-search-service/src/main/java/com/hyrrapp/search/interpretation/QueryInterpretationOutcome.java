package com.hyrrapp.search.interpretation;

/**
 * Deterministic outcome classification of a search query interpretation pass (Module 21).
 */
public enum QueryInterpretationOutcome {

    /**
     * No synonym or typo recovery alternatives were generated; only the original normalized query is used.
     */
    ORIGINAL_ONLY,

    /**
     * One or more approved synonym alternatives were added alongside the original normalized query.
     */
    SYNONYM_EXPANDED,

    /**
     * One or more bounded typographical recovery candidates were added alongside the original normalized query.
     */
    TYPO_RECOVERED,

    /**
     * Both approved synonym alternatives and bounded typographical recovery candidates were added.
     */
    SYNONYM_AND_TYPO_EXPANDED,

    /**
     * Query interpretation was bypassed via configuration toggle; original normalized query is preserved.
     */
    DISABLED_BY_CONFIG
}

