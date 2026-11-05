package com.hyrrapp.modules.search.quality.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Data Transfer Objects for HUSP Module 82: Search Quality Monitoring and Continuous Evaluation.
 */
public class SearchQualityDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchQualityOverviewDto implements Serializable {
        private long totalSearches;
        private long successfulSearches;
        private long failedSearches;
        private long zeroResultSearches;
        private long lowResultSearches;

        private double zeroResultRate;       // Percentage (0.0 to 100.0)
        private double lowResultRate;        // Percentage (0.0 to 100.0)
        private double refinementRate;       // Percentage of searches followed by query refinement
        private double filterChangeRate;     // Percentage of searches followed by filter changes
        private double resultEngagementRate; // Percentage of searches where at least 1 result was opened

        private double avgPrecisionAt10;     // IR metric across benchmark datasets (0.0 to 1.0)
        private double avgNdcgAt10;          // Graded relevance IR metric (0.0 to 1.0)
        private double avgMrr;               // Mean Reciprocal Rank (0.0 to 1.0)
        private double rankingConsistencyScore; // Consistency score (0.0 to 100.0)

        private int activeRegressionsCount;
        private LocalDateTime evaluatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RelevanceMetricsDto implements Serializable {
        private String datasetVersion;
        private String rankingConfigVersion;
        private String category;             // PEOPLE, JOB, SKILL, ALL
        private int queryCount;

        private double precisionAt5;
        private double precisionAt10;
        private double recallAt10;
        private double mrr;
        private double ndcgAt5;
        private double ndcgAt10;

        private double baselinePrecisionAt10;
        private double baselineNdcgAt10;
        private double baselineMrr;

        private double precisionDeltaPercentage;
        private double ndcgDeltaPercentage;
        private double mrrDeltaPercentage;

        private LocalDateTime evaluatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class EvaluationDatasetDto implements Serializable {
        private String datasetVersion;
        private String name;
        private String description;
        private String category;
        private int queriesCount;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class EvaluationQueryDto implements Serializable {
        private String queryId;
        private String queryText;
        private String category;
        private Map<String, Double> expectedJudgments; // docId -> graded relevance (3.0, 2.0, 1.0, 0.0)
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchQualityRegressionDto implements Serializable {
        private String regressionId;
        private String severity;             // CRITICAL, WARNING, INFO
        private String category;             // PEOPLE, JOB, SKILL
        private String metricName;           // NDCG@10, PRECISION@10, ZERO_RESULT_RATE, MRR
        private double baselineValue;
        private double observedValue;
        private double deltaPercentage;
        private double thresholdPercentage;
        private int sampleSize;
        private String evaluationDatasetVersion;
        private String rankingConfigVersion;
        private String classification;       // CONFIRMED_REGRESSION, POTENTIAL_REGRESSION, NORMAL_VARIATION, INSUFFICIENT_DATA
        private String status;               // ACTIVE, INVESTIGATING, RESOLVED, FALSE_POSITIVE
        private String investigationNotes;
        private LocalDateTime detectedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RankingConsistencyDto implements Serializable {
        private String category;
        private int queriesTested;
        private double identicalOrderRate;       // Percentage of identical rankings on unchanged data
        private double avgScoreVariance;         // Standard score variance
        private double tieBreakingStabilityRate; // Stability rate under identical relevance scores
        private String configurationVersion;
        private LocalDateTime testedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchExperienceMetricsDto implements Serializable {
        private String timeRange;
        private long totalSessions;
        private double refinementRate;           // Query reformulation percentage
        private double filterChangeRate;         // Filter addition/removal percentage
        private double recoveryAcceptanceRate;   // Rate at which zero-result suggestions are applied
        private double savedSearchReuseRate;     // Frequency of saved search executions
        private double searchToOpenRate;         // Clicks/opens per search
        private double avgDwellTimeSeconds;      // Average inspection dwell time
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SearchQualityEventDto implements Serializable {
        private String eventType; // SEARCH_EXECUTED, SEARCH_ZERO_RESULTS, SEARCH_RESULT_OPENED, SEARCH_QUERY_REFINED, SEARCH_FILTER_APPLIED, SEARCH_RECOVERY_APPLIED, SEARCH_SAVED
        private String executionId;
        private String domain;
        private String queryText;
        private Integer resultCount;
        private String targetDocumentId;
        private Integer targetRank;
        private Long userId;
        private Long tenantId;
        private LocalDateTime timestamp;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ContinuousEvaluationResultDto implements Serializable {
        private String evaluationId;
        private String datasetVersion;
        private String rankingConfigVersion;
        private String status; // COMPLETED, FAILED
        private List<RelevanceMetricsDto> categoryMetrics;
        private List<SearchQualityRegressionDto> regressionsDetected;
        private RankingConsistencyDto rankingConsistency;
        private long durationMs;
        private LocalDateTime evaluatedAt;
    }
}

