package com.hyrrapp.search.planning;

import com.hyrrapp.search.api.ValidatedSearchCriteria;

/**
 * Contract for generating a validated, bounded server-side {@link SearchExecutionPlan} (Module 24).
 */
public interface SearchQueryPlanner {

    /**
     * Analyzes validated search criteria and active retrieval mode to construct an immutable,
     * complexity-bounded {@link SearchExecutionPlan}.
     *
     * @param criteria          validated search criteria from Modules 18–22
     * @param openSearchActive  true when OpenSearch retrieval mode is active
     * @return immutable {@link SearchExecutionPlan}
     */
    SearchExecutionPlan plan(ValidatedSearchCriteria criteria, boolean openSearchActive);
}

