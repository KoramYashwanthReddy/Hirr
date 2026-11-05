package com.hyrrapp.search.zeroresult;

/**
 * Deterministic classifications for unsuccessful or low-yield search outcomes in Search Service (HUSP Module 78).
 */
public enum ZeroResultClassification {
    ZERO_RESULTS,          // Genuine zero matching results
    LOW_RESULTS,           // Result count below configured threshold (e.g. 1-3 results)
    SEARCH_ERROR,          // Upstream execution or infrastructure failure
    INVALID_QUERY,         // Query syntax, quotation, or parameter validation error
    FILTERED_OUT,          // Content matched raw query but active filters eliminated all records
    NO_RECOVERY_REQUIRED   // Search returned sufficient results (at or above threshold)
}

