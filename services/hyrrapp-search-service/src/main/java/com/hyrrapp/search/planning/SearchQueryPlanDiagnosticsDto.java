package com.hyrrapp.search.planning;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Safe, non-sensitive execution planning diagnostics for operational troubleshooting and verification (Module 24).
 *
 * <p>Never exposes physical OpenSearch index names, raw query DSL, secrets, or sensitive personal data.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SearchQueryPlanDiagnosticsDto {

    private String strategy;
    private int complexityScore;
    private int maxComplexityScore;
    private List<String> plannedDomainOrder;
    private int eligibleDomains;
    private int executableDomains;
    private int skippedDomains;
    private int plannedFacetAggregations;
    private int boundedExpansionClauses;
    private int perDomainTimeoutMs;
    private int totalOrchestrationBudgetMs;
}

