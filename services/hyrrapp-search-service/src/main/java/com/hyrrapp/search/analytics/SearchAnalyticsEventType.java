package com.hyrrapp.search.analytics;

/**
 * Categorized search interaction event types for HUSP (Module 56).
 * Strictly bounded and low-cardinality; omits all personal query text and candidate details.
 */
public enum SearchAnalyticsEventType {
    SEARCH_PERFORMED,
    SEARCH_ZERO_RESULTS,
    SEARCH_FILTER_APPLIED,
    SEARCH_REFINED,
    SEARCH_RESULT_SELECTED,
    SEARCH_ABANDONED,
    SEARCH_FEEDBACK_SUBMITTED
}

