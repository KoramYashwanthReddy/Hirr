package com.hyrrapp.modules.jobs.information;

/**
 * Explicit Information Semantics for Module 19.
 * Distinguishes data completeness from accuracy, honest disclosure from missing data,
 * and verifiable evidence from unverified claims.
 */
public enum InformationState {
    PROVIDED,
    MISSING,
    UNDISCLOSED,
    UNKNOWN,
    UNVERIFIED,
    VERIFIED,
    CONFLICTING,
    NOT_APPLICABLE
}

