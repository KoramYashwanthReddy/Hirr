package com.hyrrapp.search.contract;

/**
 * Compatibility classification levels for HUSP search API and event contract evolution.
 */
public enum SearchContractCompatibilityLevel {
    /**
     * Non-breaking: Addition of an optional field, new endpoint, or new event type.
     */
    COMPATIBLE_ADDITIVE,

    /**
     * Non-breaking: Relaxed validation or adding an optional parameter with safe default.
     */
    COMPATIBLE_OPTIONAL,

    /**
     * Breaking: Removal or renaming of an existing field.
     */
    BREAKING_FIELD_REMOVED,

    /**
     * Breaking: Data type or serialization format mutation.
     */
    BREAKING_TYPE_CHANGED,

    /**
     * Breaking: Making a previously optional field required.
     */
    BREAKING_VALIDATION_TIGHTENED,

    /**
     * Breaking: Semantic interpretation, filtering rules, or security context altered.
     */
    BREAKING_SEMANTICS_CHANGED
}

