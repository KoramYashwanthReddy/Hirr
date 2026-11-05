package com.hyrrapp.search.ranking.benchmark;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Machine-readable suite evaluation report for HUSP relevance benchmarking (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BenchmarkSuiteEvaluationReport {

    private String datasetVersion;
    private Instant timestamp;
    private String executionMode;
    private int totalQueriesEvaluated;

    private double meanPrecisionAt3;
    private double meanPrecisionAt5;
    private double meanRecallAt3;
    private double meanRecallAt5;
    private double meanReciprocalRank;
    private double meanNdcgAt3;
    private double meanNdcgAt5;
    private double meanDuplicateRate;

    @Builder.Default
    private Map<String, DomainEvaluationSummary> domainSummaries = new LinkedHashMap<>();

    @Builder.Default
    private List<QueryResultEvaluation> queryEvaluations = List.of();

    private boolean allExpectationsMet;

    @Builder.Default
    private List<String> failedQueryIds = List.of();

    private String configurationSummary;
}

