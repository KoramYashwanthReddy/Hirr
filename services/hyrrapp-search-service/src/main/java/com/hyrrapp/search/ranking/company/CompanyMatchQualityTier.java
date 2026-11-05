package com.hyrrapp.search.ranking.company;

/**
 * Deterministic classification of query-to-company match quality (Module 28).
 */
public enum CompanyMatchQualityTier {

    /**
     * Valid retrieval score coupled with strong company name match (>= 2.00) or industry match (>= 1.50).
     */
    STRONG_QUERY_MATCH,

    /**
     * Valid retrieval score coupled with partial name, industry, location, or description alignment (> 0.0).
     */
    PARTIAL_QUERY_MATCH,

    /**
     * Valid retrieval score (>= 0.0) without additional structured DTO field boost.
     */
    WEAK_OR_BROAD_MATCH,

    /**
     * Retrieval score is missing (null), non-finite (NaN/Infinity), negative, or company record is not ACTIVE;
     * no numeric relevance score is fabricated.
     */
    MISSING_OR_UNUSABLE_SCORE
}

