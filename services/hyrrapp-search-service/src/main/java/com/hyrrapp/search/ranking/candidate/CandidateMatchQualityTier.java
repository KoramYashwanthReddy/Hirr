package com.hyrrapp.search.ranking.candidate;

/**
 * Deterministic classification of query-to-candidate match quality (Module 26).
 */
public enum CandidateMatchQualityTier {

    /**
     * Valid retrieval score coupled with strong explicit skill match (>= 1.50) or headline phrase/multi-token match (>= 1.50).
     */
    STRONG_MATCH,

    /**
     * Valid retrieval score coupled with at least one verified skill, headline token, or location alignment boost (> 0.0).
     */
    PARTIAL_MATCH,

    /**
     * Valid retrieval score (> 0.0) without additional structured skill/headline/location boost on DTO fields.
     */
    WEAK_OR_BROAD_MATCH,

    /**
     * Retrieval score is missing (null) or invalid (NaN, Infinity, negative); no numeric score is fabricated.
     */
    MISSING_OR_UNUSABLE_MATCH
}

