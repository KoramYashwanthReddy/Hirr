package com.hyrrapp.search.ranking.crossdomain;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Transparent, safe operational diagnostics for cross-domain ranking, deduplication,
 * and diversification (Module 29). Never leaks internal document contents or PII.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CrossDomainExecutionDiagnosticsDto {

    /**
     * Applied cross-domain ordering policy identifier.
     */
    private String policyId;

    /**
     * Score comparability state (e.g. "HETEROGENEOUS_UNNORMALIZED_RAW_SCORES").
     */
    private String scoreComparabilityState;

    /**
     * Number of normalized candidate hits supplied to the cross-domain processor.
     */
    private int initialHitCount;

    /**
     * Number of unique hits remaining after identity-based deduplication.
     */
    private int deduplicatedHitCount;

    /**
     * Number of duplicate candidate hits removed.
     */
    private int duplicatesRemovedCount;

    /**
     * Whether diversification reordering was applied.
     */
    private boolean diversificationApplied;

    /**
     * Reason if diversification was skipped (e.g. "SINGLE_DOMAIN_SEARCH", "EXPLICIT_NON_RELEVANCE_SORT", "INSUFFICIENT_ITEMS").
     */
    private String diversificationSkippedReason;

    /**
     * Number of items shifted or reordered by the diversification engine.
     */
    private int itemsReorderedCount;

    /**
     * Final number of blended results returned.
     */
    private int finalBlendedCount;
}

