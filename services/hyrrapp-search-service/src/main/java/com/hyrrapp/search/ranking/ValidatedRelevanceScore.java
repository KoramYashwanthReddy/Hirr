package com.hyrrapp.search.ranking;

import lombok.Builder;
import lombok.Getter;

/**
 * Immutable representation of a validated and sanitized relevance score (Module 25).
 *
 * <p>Never fabricates numeric relevance values when a score is missing, negative, or non-finite.
 */
@Getter
@Builder
public final class ValidatedRelevanceScore {

    private final Double rawScore;
    private final Double sanitizedScore;
    private final ScoreValidityState validityState;
    private final boolean validScore;

    /**
     * Validates a raw retrieval score against finite, non-negative, and upper-bound rules.
     */
    public static ValidatedRelevanceScore evaluate(Double rawScore, double maxBoundedScore) {
        if (rawScore == null) {
            return ValidatedRelevanceScore.builder()
                    .rawScore(null)
                    .sanitizedScore(null)
                    .validityState(ScoreValidityState.MISSING)
                    .validScore(false)
                    .build();
        }
        if (Double.isNaN(rawScore) || Double.isInfinite(rawScore)) {
            return ValidatedRelevanceScore.builder()
                    .rawScore(rawScore)
                    .sanitizedScore(null)
                    .validityState(ScoreValidityState.INVALID_NON_FINITE)
                    .validScore(false)
                    .build();
        }
        if (rawScore < 0.0d) {
            return ValidatedRelevanceScore.builder()
                    .rawScore(rawScore)
                    .sanitizedScore(null)
                    .validityState(ScoreValidityState.INVALID_NEGATIVE)
                    .validScore(false)
                    .build();
        }
        // Normalize -0.0d to +0.0d
        double normalized = rawScore == 0.0d ? 0.0d : rawScore;
        if (normalized > maxBoundedScore) {
            return ValidatedRelevanceScore.builder()
                    .rawScore(rawScore)
                    .sanitizedScore(maxBoundedScore)
                    .validityState(ScoreValidityState.CLAMPED_UPPER_BOUND)
                    .validScore(true)
                    .build();
        }
        return ValidatedRelevanceScore.builder()
                .rawScore(rawScore)
                .sanitizedScore(normalized)
                .validityState(ScoreValidityState.VALID)
                .validScore(true)
                .build();
    }
}

