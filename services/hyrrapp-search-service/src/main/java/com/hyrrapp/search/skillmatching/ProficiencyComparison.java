package com.hyrrapp.search.skillmatching;

/**
 * Deterministic comparison result between candidate proficiency and job requirement (Module 66).
 */
public enum ProficiencyComparison {
    MEETS_REQUIREMENT,
    EXCEEDS_REQUIREMENT,
    BELOW_REQUIREMENT,
    NOT_SPECIFIED,
    INSUFFICIENT_EVIDENCE
}
