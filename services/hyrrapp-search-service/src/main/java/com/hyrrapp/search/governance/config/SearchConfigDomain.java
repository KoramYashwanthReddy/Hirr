package com.hyrrapp.search.governance.config;

/**
 * Functional domains of HUSP search configuration (Module 57).
 */
public enum SearchConfigDomain {
    /**
     * Settings governing query execution, pagination limits, and query length.
     */
    QUERY_EXECUTION,

    /**
     * Settings governing scoring weights, field boosts, and cross-domain diversification.
     */
    RELEVANCE_RANKING,

    /**
     * Settings governing bulkhead concurrency permits, timeouts, and retry policies.
     */
    RELIABILITY_CAPACITY,

    /**
     * Operational feature toggles governing search capabilities.
     */
    FEATURE_FLAGS
}

