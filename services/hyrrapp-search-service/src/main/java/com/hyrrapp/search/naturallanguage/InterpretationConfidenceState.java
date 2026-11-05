package com.hyrrapp.search.naturallanguage;

/**
 * Deterministic interpretation state indicating rule matching confidence and clarity (Module 62).
 * <p>
 * Does not use probabilistic or machine learning scores.
 */
public enum InterpretationConfidenceState {
    EXACT_MATCH,
    RULE_MATCH,
    MULTIPLE_POSSIBLE_INTERPRETATIONS,
    PARTIAL_INTERPRETATION,
    UNSUPPORTED_EXPRESSION,
    CLARIFICATION_REQUIRED
}

