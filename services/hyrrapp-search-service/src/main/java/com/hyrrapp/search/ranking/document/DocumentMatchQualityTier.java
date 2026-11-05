package com.hyrrapp.search.ranking.document;

/**
 * Deterministic classification of query-to-document match quality (Module 28).
 */
public enum DocumentMatchQualityTier {

    /**
     * Valid retrieval score coupled with strong title match (>= 2.00) or category match (>= 1.50).
     */
    STRONG_QUERY_MATCH,

    /**
     * Valid retrieval score coupled with partial title, category, or filename alignment (> 0.0).
     */
    PARTIAL_QUERY_MATCH,

    /**
     * Valid retrieval score (>= 0.0) without additional structured DTO field boost.
     */
    WEAK_OR_BROAD_MATCH,

    /**
     * Retrieval score is missing (null), non-finite (NaN/Infinity), negative, document is inactive,
     * or tenant boundary is violated; no numeric relevance score is fabricated.
     */
    MISSING_OR_UNUSABLE_SCORE
}

