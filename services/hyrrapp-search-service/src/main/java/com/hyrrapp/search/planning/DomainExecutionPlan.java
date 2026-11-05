package com.hyrrapp.search.planning;

import com.hyrrapp.search.api.SearchFilterCriterion;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.interpretation.TypoRecoveryCandidate;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/**
 * Immutable server-generated execution plan for a single participating search domain (Module 24).
 *
 * <p>Pre-resolves the target read alias, scopes filters and facets strictly to those supported
 * by the domain, bounds synonym/typo expansion clauses, and preserves mandatory tenant isolation.
 */
@Getter
@Builder
public final class DomainExecutionPlan {

    private final SearchEntityType entityType;
    private final int domainPriority;
    private final boolean executable;
    private final String skipReason;
    private final String resolvedReadAlias;
    private final List<SearchFilterCriterion> applicableFilters;
    private final List<String> applicableFacets;
    private final List<String> boundedSynonymAlternatives;
    private final List<TypoRecoveryCandidate> boundedTypoCandidates;
    private final List<String> boundedFallbackQueries;
    private final int candidateRetrievalLimit;
    private final int timeoutMs;
    private final boolean mandatoryTenantFilterRequired;
    private final Long effectiveTenantId;

    public List<SearchFilterCriterion> getApplicableFilters() {
        return applicableFilters != null ? List.copyOf(applicableFilters) : List.of();
    }

    public List<String> getApplicableFacets() {
        return applicableFacets != null ? List.copyOf(applicableFacets) : List.of();
    }

    public List<String> getBoundedSynonymAlternatives() {
        return boundedSynonymAlternatives != null ? List.copyOf(boundedSynonymAlternatives) : List.of();
    }

    public List<TypoRecoveryCandidate> getBoundedTypoCandidates() {
        return boundedTypoCandidates != null ? List.copyOf(boundedTypoCandidates) : List.of();
    }

    public List<String> getBoundedFallbackQueries() {
        return boundedFallbackQueries != null ? List.copyOf(boundedFallbackQueries) : List.of();
    }
}

