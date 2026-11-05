package com.hyrrapp.search.ranking;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Getter;

/**
 * Immutable typed ranking candidate wrapping an authorized, eligible domain result DTO
 * and its validated relevance score metadata (Module 25).
 *
 * @param <T> domain result DTO type
 */
@Getter
@Builder(toBuilder = true)
public final class RankingCandidate<T> {

    private final String canonicalId;
    private final SearchEntityType entityType;
    private final Long entityId;
    private final int retrievalOrderIndex;
    private final ValidatedRelevanceScore validatedScore;
    private final Double effectiveRankScore;
    private final String appliedPolicyId;
    private final T payload;

    public boolean hasValidRankScore() {
        return effectiveRankScore != null
                && Double.isFinite(effectiveRankScore)
                && effectiveRankScore >= 0.0d;
    }
}

