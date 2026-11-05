package com.hyrrapp.search.planning;

/**
 * Deterministic execution strategies selected by {@link SearchQueryPlanner} based on
 * verified request shape and domain capabilities (Module 24).
 */
public enum QueryExecutionStrategy {

    /**
     * Single target domain with direct lexical/keyword retrieval and no synonym/typo expansion or facets.
     */
    SINGLE_DOMAIN_FOCUSED,

    /**
     * Single target domain with bounded synonym/typo expansion and/or facet aggregations.
     */
    SINGLE_DOMAIN_EXPANDED,

    /**
     * Multi-domain universal search with canonical priority ordering and domain-scoped filter/facet pruning.
     */
    MULTI_DOMAIN_SELECTIVE,

    /**
     * Multi-domain universal search with bounded synonym/typo expansion and complexity-capped candidate retrieval.
     */
    MULTI_DOMAIN_BOUNDED_EXPANSION
}

