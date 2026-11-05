package com.hyrrapp.search.ranking.job;

/**
 * Deterministic classification of query-to-job match quality (Module 27).
 */
public enum JobMatchQualityTier {

    /**
     * Valid retrieval score coupled with strong title match (>= 2.00) or required skill match (>= 1.50).
     */
    STRONG_QUERY_MATCH,

    /**
     * Valid retrieval score coupled with partial title, skill, contextual attribute, or description alignment (> 0.0).
     */
    PARTIAL_QUERY_MATCH,

    /**
     * Valid retrieval score (>= 0.0) without additional structured DTO field boost.
     */
    WEAK_OR_BROAD_MATCH,

    /**
     * Retrieval score is missing (null), non-finite (NaN/Infinity), negative, or job record is not ACTIVE;
     * no numeric relevance score is fabricated.
     */
    MISSING_OR_UNUSABLE_SCORE
}

