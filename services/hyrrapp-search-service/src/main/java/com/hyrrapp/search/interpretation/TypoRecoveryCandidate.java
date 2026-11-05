package com.hyrrapp.search.interpretation;

import lombok.Builder;
import lombok.Value;

/**
 * Represents a bounded, deterministic typographical recovery alternative for a single query token (Module 21).
 */
@Value
@Builder
public class TypoRecoveryCandidate {

    /**
     * The original normalized query token (e.g., {@code "kubernets"}).
     */
    String originalToken;

    /**
     * The recovered canonical domain term (e.g., {@code "kubernetes"}).
     */
    String recoveredTerm;

    /**
     * The full normalized query string with {@link #originalToken} replaced by {@link #recoveredTerm}.
     */
    String recoveredQueryPhrase;

    /**
     * Calculated Damerau-Levenshtein edit distance (1 or 2).
     */
    int editDistance;
}

