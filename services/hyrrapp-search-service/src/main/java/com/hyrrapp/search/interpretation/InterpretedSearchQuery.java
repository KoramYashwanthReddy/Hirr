package com.hyrrapp.search.interpretation;

import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable output contract of the HUSP Query Interpretation layer (Module 21).
 *
 * <p>Always preserves the caller's {@link #originalNormalizedQuery} intact as the primary search intent,
 * while attaching bounded, lower-weighted synonym and typo-recovery alternatives for downstream retrieval.
 */
@Value
@Builder
public class InterpretedSearchQuery {

    /**
     * The original validated and normalized query from Module 19 (never overwritten or discarded).
     */
    NormalizedSearchQuery originalNormalizedQuery;

    /**
     * Bounded list of normalized synonym query alternatives (excludes the original normalized query).
     */
    @Builder.Default
    List<String> synonymAlternatives = Collections.emptyList();

    /**
     * Bounded list of deterministic typographical recovery candidates.
     */
    @Builder.Default
    List<TypoRecoveryCandidate> typoRecoveryCandidates = Collections.emptyList();

    /**
     * Identifiers of governed synonym rules applied during this interpretation pass.
     */
    @Builder.Default
    List<String> appliedSynonymRuleIds = Collections.emptyList();

    /**
     * Tokens eligible for bounded OpenSearch fuzziness (length >= minTypoTokenLength, alphanumeric only).
     */
    @Builder.Default
    List<String> fuzzyEligibleTokens = Collections.emptyList();

    /**
     * Outcome classification of the interpretation pass.
     */
    QueryInterpretationOutcome outcome;

    public boolean hasAlternatives() {
        return (synonymAlternatives != null && !synonymAlternatives.isEmpty())
                || (typoRecoveryCandidates != null && !typoRecoveryCandidates.isEmpty());
    }

    public static InterpretedSearchQuery originalOnly(NormalizedSearchQuery normalizedQuery, QueryInterpretationOutcome outcome) {
        Objects.requireNonNull(normalizedQuery, "normalizedQuery must not be null");
        return InterpretedSearchQuery.builder()
                .originalNormalizedQuery(normalizedQuery)
                .synonymAlternatives(Collections.emptyList())
                .typoRecoveryCandidates(Collections.emptyList())
                .appliedSynonymRuleIds(Collections.emptyList())
                .fuzzyEligibleTokens(Collections.emptyList())
                .outcome(outcome != null ? outcome : QueryInterpretationOutcome.ORIGINAL_ONLY)
                .build();
    }
}

