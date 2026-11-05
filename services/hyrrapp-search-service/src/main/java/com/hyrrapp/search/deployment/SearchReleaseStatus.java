package com.hyrrapp.search.deployment;

/**
 * High-level status classification for HUSP deployment and pre-release gates (Module 50).
 */
public enum SearchReleaseStatus {
    /**
     * All required and optional infrastructure and security checks succeeded.
     */
    PASSED,

    /**
     * Required checks succeeded; optional components operate in documented fallback mode (e.g. local projection).
     */
    PASSED_WITH_WARNINGS,

    /**
     * One or more non-critical prerequisites require operator intervention before proceeding.
     */
    BLOCKED,

    /**
     * Critical failure: mandatory security, database, or configuration check failed. Deployment must halt.
     */
    FAILED
}

