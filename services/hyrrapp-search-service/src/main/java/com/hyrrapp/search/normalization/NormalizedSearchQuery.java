package com.hyrrapp.search.normalization;

import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.List;

/**
 * Immutable output contract for the HUSP Search Query Normalization and Text Analysis pipeline (Module 19).
 * Separates canonical case-preserving display text, locale-independent lowercased matching text,
 * ASCII-folded text for OpenSearch analyzer alignment, and bounded lexical tokens.
 */
@Value
@Builder
public class NormalizedSearchQuery {

    /**
     * Unicode NFC-normalized, control/invisible-character stripped, whitespace-collapsed,
     * punctuation-normalized query preserving original letter case for display and case-sensitive contexts.
     */
    String canonicalDisplayQuery;

    /**
     * Locale.ROOT lowercased representation of the normalized query for case-insensitive matching.
     */
    String normalizedMatchingQuery;

    /**
     * Latin diacritic ASCII-folded representation of {@link #normalizedMatchingQuery} aligned with
     * OpenSearch {@code asciifolding} token filters, while preserving non-Latin scripts intact.
     */
    String asciiFoldedQuery;

    /**
     * Unmodifiable list of bounded, normalized lexical tokens preserving meaningful technical symbols
     * (e.g., {@code c++}, {@code c#}, {@code .net}, {@code node.js}, {@code full-stack}, {@code ci/cd}).
     */
    List<String> tokens;

    /**
     * Character length of {@link #canonicalDisplayQuery} after Unicode NFC normalization.
     */
    int characterLength;

    /**
     * Number of extracted searchable lexical tokens.
     */
    int tokenCount;

    /**
     * Deterministic outcome classification of the normalization pass.
     */
    QueryNormalizationOutcome outcome;

    /**
     * Safe, non-sensitive diagnostic code or reason when input is empty or rejected.
     * Never echoes raw sensitive user query text.
     */
    String diagnosticReason;

    /**
     * Returns true if the normalized query is within limits and contains at least one searchable token.
     */
    public boolean isValidSearchable() {
        return (outcome == QueryNormalizationOutcome.UNCHANGED || outcome == QueryNormalizationOutcome.NORMALIZED)
                && tokens != null
                && !tokens.isEmpty()
                && canonicalDisplayQuery != null
                && !canonicalDisplayQuery.isBlank();
    }

    public static NormalizedSearchQuery empty(String diagnosticReason) {
        return NormalizedSearchQuery.builder()
                .canonicalDisplayQuery("")
                .normalizedMatchingQuery("")
                .asciiFoldedQuery("")
                .tokens(Collections.emptyList())
                .characterLength(0)
                .tokenCount(0)
                .outcome(QueryNormalizationOutcome.EMPTY_AFTER_NORMALIZATION)
                .diagnosticReason(diagnosticReason)
                .build();
    }

    public static NormalizedSearchQuery rejectedLimit(String diagnosticReason, int observedLength, int observedTokens) {
        return NormalizedSearchQuery.builder()
                .canonicalDisplayQuery("")
                .normalizedMatchingQuery("")
                .asciiFoldedQuery("")
                .tokens(Collections.emptyList())
                .characterLength(observedLength)
                .tokenCount(observedTokens)
                .outcome(QueryNormalizationOutcome.REJECTED_LIMIT_EXCEEDED)
                .diagnosticReason(diagnosticReason)
                .build();
    }
}

