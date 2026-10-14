package com.hyrrapp.modules.integration.versioning.model;

/**
 * Classification category for an integration configuration revision.
 */
public enum ChangeClassification {
    DOCUMENTATION_ONLY,
    NON_BREAKING,
    CONFIGURATION_CHANGE,
    SECURITY_SENSITIVE,
    POTENTIALLY_BREAKING,
    BREAKING
}
