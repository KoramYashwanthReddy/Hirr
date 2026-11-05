package com.hyrrapp.search.dynamicfilter;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.security.SearchPrincipal;

import java.util.List;

/**
 * Service contract for Module 65: Advanced Dynamic Filters and Multi-Criteria Query Composition.
 */
public interface DynamicFilterService {

    /**
     * Discovers authorized filter definitions dynamically based on domain and caller principal.
     */
    List<DynamicFilterDefinitionDto> getFilterDefinitions(SearchEntityType domain, SearchPrincipal principal);

    /**
     * Validates a dynamic filter composition tree against complexity, types, and permissions.
     */
    DynamicFilterPreviewDto validate(DynamicFilterRequest request, SearchPrincipal principal);

    /**
     * Generates a dual preview (human-readable string + compiled Boolean query) for a filter composition.
     */
    DynamicFilterPreviewDto preview(DynamicFilterRequest request, SearchPrincipal principal);

    /**
     * Executes a dynamic filter search composition, integrating base query with filters.
     */
    GlobalSearchResponse execute(DynamicFilterRequest request, SearchPrincipal principal);

    /**
     * Calculates dynamic facet aggregations for the domain and filtered criteria.
     */
    List<DynamicFacetResultDto> getFacets(DynamicFilterRequest request, SearchPrincipal principal);
}

