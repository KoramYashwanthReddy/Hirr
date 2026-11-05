package com.hyrrapp.search.interpretation;

/**
 * Expansion direction for a governed HUSP synonym rule (Module 21).
 */
public enum SynonymDirection {

    /**
     * Matching either the canonical term or any alternative expands to the other terms in the equivalence group.
     */
    BIDIRECTIONAL,

    /**
     * One-way expansion: matching the canonical term expands to the configured alternatives,
     * but matching an alternative does not expand back to the canonical term.
     */
    DIRECTIONAL
}

