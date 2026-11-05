package com.hyrrapp.search.planning;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/**
 * Immutable server-generated execution plan for a validated search request (Module 24).
 */
@Getter
@Builder
public final class SearchExecutionPlan {

    private final String correlationId;
    private final QueryExecutionStrategy strategy;
    private final ValidatedSearchCriteria validatedCriteria;
    private final QueryComplexityEstimate complexityEstimate;
    private final List<DomainExecutionPlan> domainPlans;
    private final int eligibleDomainCount;
    private final int executableDomainCount;
    private final int skippedDomainCount;
    private final int totalFacetAggregationsPlanned;
    private final int boundedExpansionCount;
    private final int perDomainTimeoutMs;
    private final int totalOrchestrationBudgetMs;
    private final SearchQueryPlanDiagnosticsDto diagnostics;

    public List<DomainExecutionPlan> getDomainPlans() {
        return domainPlans != null ? List.copyOf(domainPlans) : List.of();
    }
}

