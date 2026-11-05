package com.hyrrapp.search.ranking.benchmark;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Domain-level aggregated ranking metrics summary (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DomainEvaluationSummary {

    private String domainCode;
    private int evaluatedQueryCount;
    private double meanPrecisionAt3;
    private double meanPrecisionAt5;
    private double meanRecallAt3;
    private double meanRecallAt5;
    private double meanReciprocalRank;
    private double meanNdcgAt3;
    private double meanNdcgAt5;
    private double meanDuplicateRate;
    private boolean domainExpectationsMet;
}

