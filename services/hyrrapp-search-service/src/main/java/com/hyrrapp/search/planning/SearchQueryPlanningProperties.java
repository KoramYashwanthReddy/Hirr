package com.hyrrapp.search.planning;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Typed, validated configuration properties for HUSP Search Query Planning and Execution Optimization (Module 24).
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "hyrrapp.search.planning")
public class SearchQueryPlanningProperties {

    /**
     * Master switch for the HUSP query-planning and complexity-gating layer.
     */
    private boolean enabled = true;

    /**
     * Maximum number of participating search domains allowed in a single request (1..5).
     */
    private int maxParticipatingDomains = 4;

    /**
     * Maximum number of normalized query tokens permitted in a single query (1..32).
     */
    private int maxQueryTokens = 16;

    /**
     * Maximum number of structured filter criteria permitted in a single request (1..20).
     */
    private int maxFilterCriteria = 10;

    /**
     * Maximum number of requested facet keys permitted in a single request (1..8).
     */
    private int maxRequestedFacets = 5;

    /**
     * Maximum number of governed synonym + typo-recovery expansion clauses per domain (0..12).
     */
    private int maxExpansionClauses = 6;

    /**
     * Maximum composite query complexity score allowed before a request is rejected (10..500).
     */
    private int maxComplexityScore = 120;

    /**
     * Per-domain execution timeout in milliseconds (250..10000).
     */
    private int perDomainTimeoutMs = 2500;

    /**
     * Total orchestration time budget across all participating domains in milliseconds (500..30000).
     */
    private int totalOrchestrationBudgetMs = 6000;

    /**
     * Maximum local/candidate retrieval window per domain (50..10000).
     */
    private int maxCandidateWindowPerDomain = 1000;

    @PostConstruct
    public void validateConfiguration() {
        if (maxParticipatingDomains < 1 || maxParticipatingDomains > 5) {
            throw new IllegalArgumentException("maxParticipatingDomains must be between 1 and 5, got: " + maxParticipatingDomains);
        }
        if (maxQueryTokens < 1 || maxQueryTokens > 32) {
            throw new IllegalArgumentException("maxQueryTokens must be between 1 and 32, got: " + maxQueryTokens);
        }
        if (maxFilterCriteria < 1 || maxFilterCriteria > 20) {
            throw new IllegalArgumentException("maxFilterCriteria must be between 1 and 20, got: " + maxFilterCriteria);
        }
        if (maxRequestedFacets < 1 || maxRequestedFacets > 8) {
            throw new IllegalArgumentException("maxRequestedFacets must be between 1 and 8, got: " + maxRequestedFacets);
        }
        if (maxExpansionClauses < 0 || maxExpansionClauses > 12) {
            throw new IllegalArgumentException("maxExpansionClauses must be between 0 and 12, got: " + maxExpansionClauses);
        }
        if (maxComplexityScore < 10 || maxComplexityScore > 500) {
            throw new IllegalArgumentException("maxComplexityScore must be between 10 and 500, got: " + maxComplexityScore);
        }
        if (perDomainTimeoutMs < 250 || perDomainTimeoutMs > 10_000) {
            throw new IllegalArgumentException("perDomainTimeoutMs must be between 250 and 10000, got: " + perDomainTimeoutMs);
        }
        if (totalOrchestrationBudgetMs < 500 || totalOrchestrationBudgetMs > 30_000) {
            throw new IllegalArgumentException("totalOrchestrationBudgetMs must be between 500 and 30000, got: " + totalOrchestrationBudgetMs);
        }
        if (totalOrchestrationBudgetMs < perDomainTimeoutMs) {
            throw new IllegalArgumentException("totalOrchestrationBudgetMs (" + totalOrchestrationBudgetMs
                    + ") must be >= perDomainTimeoutMs (" + perDomainTimeoutMs + ")");
        }
        if (maxCandidateWindowPerDomain < 50 || maxCandidateWindowPerDomain > 10_000) {
            throw new IllegalArgumentException("maxCandidateWindowPerDomain must be between 50 and 10000, got: " + maxCandidateWindowPerDomain);
        }
    }
}

