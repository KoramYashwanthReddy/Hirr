package com.hyrrapp.search.ranking;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;

import java.util.List;

/**
 * Extension point for domain-specific relevance scoring strategies (Module 25 foundation for Modules 26–28).
 *
 * <p>Implementations must be registered as explicit server-side beans (never loaded via reflection
 * or client-supplied class names) and must operate strictly on authorized {@link RankingCandidate} inputs.
 */
public interface DomainRankingStrategy {

    /**
     * Returns the canonical search entity type governed by this strategy.
     */
    SearchEntityType getSupportedEntityType();

    /**
     * Returns the immutable policy identifier for audit and diagnostics.
     */
    String getPolicyId();

    /**
     * Computes or refines effective rank scores for the supplied eligible candidates.
     *
     * @param eligibleCandidates immutable list of validated, authorized candidates
     * @param criteria           validated search criteria
     * @param <T>                domain DTO type
     * @return candidates with updated effectiveRankScore and appliedPolicyId
     */
    <T> List<RankingCandidate<T>> scoreCandidates(
            List<RankingCandidate<T>> eligibleCandidates,
            ValidatedSearchCriteria criteria
    );
}

