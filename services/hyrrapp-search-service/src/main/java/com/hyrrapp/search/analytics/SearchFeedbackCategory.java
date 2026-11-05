package com.hyrrapp.search.analytics;

/**
 * Standardized, non-free-text feedback categories for HUSP (Module 56).
 * Avoids unstructured free-text collection to prevent unintentional leakage of candidate PII.
 */
public enum SearchFeedbackCategory {
    RELEVANT_RESULTS,
    IRRELEVANT_RESULTS,
    NO_USEFUL_RESULTS,
    INCORRECT_FILTERING,
    MISSING_EXPECTED_RESULTS,
    OTHER_QUALITY_ISSUE
}

