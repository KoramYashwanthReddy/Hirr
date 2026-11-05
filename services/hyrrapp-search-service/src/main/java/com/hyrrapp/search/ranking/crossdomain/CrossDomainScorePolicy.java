package com.hyrrapp.search.ranking.crossdomain;

/**
 * Verified Cross-Domain Score and Relevance Policy for Module 29.
 *
 * <p>Architectural invariants:
 * <ul>
 *   <li><b>Raw Score Incomparability:</b> Raw BM25 retrieval scores from separate OpenSearch index
 *       families (candidates, jobs, companies, documents) have disparate term frequencies, document
 *       frequencies, field boosts, and length normalizations. Directly comparing raw scores across
 *       heterogeneous index collections is mathematically invalid and statistically misleading.</li>
 *   <li><b>Rank-Priority Interleaving (RPI):</b> When cross-domain relevance ranking is required,
 *       HUSP applies deterministic Round-Robin Rank-Priority Interleaving. Results are ordered primarily
 *       by intra-domain rank ({@code domainRank ASC}), then by canonical domain priority
 *       ({@code domainPriority ASC}: {@code JOB (1) -> COMPANY (2) -> CANDIDATE (3) -> DOCUMENT (4)}),
 *       and finally by canonical composite identity ({@code canonicalId ASC}) for deterministic tie-breaking.</li>
 *   <li><b>Shared-Field Direct Comparison:</b> When an explicit non-relevance sort is requested
 *       (e.g., {@code title_asc}, {@code title_desc}, {@code date_desc}, {@code date_asc}), items are
 *       ordered across domains directly by the shared field value, using {@code domainPriority ASC}
 *       and {@code canonicalId ASC} as deterministic tie-breakers.</li>
 * </ul>
 */
public final class CrossDomainScorePolicy {

    public static final String POLICY_ID = "CROSS_DOMAIN_RANK_PRIORITY_INTERLEAVING_V1";
    public static final String SCORE_COMPATIBILITY_STATUS = "HETEROGENEOUS_UNNORMALIZED_RAW_SCORES";

    private CrossDomainScorePolicy() {
        // Utility / policy constant class
    }
}

