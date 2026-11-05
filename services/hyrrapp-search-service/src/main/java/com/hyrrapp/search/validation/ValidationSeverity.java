package com.hyrrapp.search.validation;

/**
 * Severity taxonomy for HUSP search validation findings.
 */
public enum ValidationSeverity {
    /**
     * Confirmed tenant-isolation violation or prohibited sensitive-field/secret exposure.
     */
    CRITICAL,

    /**
     * Confirmed source/index corruption, incorrect visibility, or ineligible document retention.
     */
    HIGH,

    /**
     * Missing, stale, or structurally invalid document affecting search correctness.
     */
    MEDIUM,

    /**
     * Non-critical schema or metadata inconsistency.
     */
    LOW,

    /**
     * Informational observation or coverage limitation that does not establish a defect.
     */
    INFORMATIONAL
}

