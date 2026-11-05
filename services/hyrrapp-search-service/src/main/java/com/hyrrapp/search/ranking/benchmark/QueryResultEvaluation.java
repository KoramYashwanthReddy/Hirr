package com.hyrrapp.search.ranking.benchmark;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Metric evaluation results for an individual benchmark query (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QueryResultEvaluation {

    private String queryId;
    private String queryText;
    private String targetDomain;
    private List<String> returnedResultIds;

    @Builder.Default
    private Map<Integer, Double> precisionAtK = new LinkedHashMap<>();

    @Builder.Default
    private Map<Integer, Double> recallAtK = new LinkedHashMap<>();

    private double reciprocalRank;

    @Builder.Default
    private Map<Integer, Double> ndcgAtK = new LinkedHashMap<>();

    private double duplicateRate;
    private boolean topResultMatchesExpected;
    private String notes;
}

