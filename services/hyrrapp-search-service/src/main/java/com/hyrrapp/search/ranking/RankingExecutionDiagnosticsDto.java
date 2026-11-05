package com.hyrrapp.search.ranking;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Safe, non-sensitive ranking diagnostics for operational troubleshooting and verification (Module 25).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RankingExecutionDiagnosticsDto {

    private String entityType;
    private String policyId;
    private boolean explicitSortPreserved;
    private int eligibleCandidatesRanked;
    private int validScoreCount;
    private int missingOrInvalidScoreCount;
    private int skippedMalformedCandidateCount;
    private boolean fallbackApplied;
    private String fallbackReason;
    private long durationMs;
}

