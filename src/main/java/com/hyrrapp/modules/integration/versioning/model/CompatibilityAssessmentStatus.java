package com.hyrrapp.modules.integration.versioning.model;

/**
 * Compatibility status of a configuration revision against provider schemas and system invariants.
 */
public enum CompatibilityAssessmentStatus {
    VALIDATED,
    WARNING,
    INVALID,
    UNKNOWN,
    BLOCKED
}
