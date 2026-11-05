package com.hyrrapp.search.planning;

import lombok.Builder;
import lombok.Getter;

/**
 * Immutable complexity and cost estimate computed from measurable, verified request signals (Module 24).
 */
@Getter
@Builder
public final class QueryComplexityEstimate {

    private final int participatingDomainCount;
    private final int executableDomainCount;
    private final int queryTokenCount;
    private final int totalSearchableFieldCount;
    private final int filterCount;
    private final int requestedFacetCount;
    private final int expansionAlternativeCount;
    private final int requestedPageSize;
    private final long paginationWindowDepth;
    private final int computedComplexityScore;
    private final int maxAllowedComplexityScore;
    private final boolean withinLimits;
    private final String violatedLimitField;
    private final String rejectionReason;
}

