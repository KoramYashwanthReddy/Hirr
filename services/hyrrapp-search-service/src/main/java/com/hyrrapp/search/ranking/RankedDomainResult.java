package com.hyrrapp.search.ranking;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/**
 * Immutable result of applying the HUSP Relevance Scoring and Ranking Framework to a domain candidate list (Module 25).
 *
 * @param <T> domain result DTO type
 */
@Getter
@Builder
public final class RankedDomainResult<T> {

    private final SearchEntityType entityType;
    private final String policyId;
    private final List<T> rankedItems;
    private final List<RankingCandidate<T>> rankedCandidates;
    private final RankingExecutionDiagnosticsDto diagnostics;

    public List<T> getRankedItems() {
        return rankedItems != null ? List.copyOf(rankedItems) : List.of();
    }

    public List<RankingCandidate<T>> getRankedCandidates() {
        return rankedCandidates != null ? List.copyOf(rankedCandidates) : List.of();
    }
}

