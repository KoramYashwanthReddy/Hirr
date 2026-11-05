package com.hyrrapp.modules.search.performance.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.*;

public class SearchPerformanceDtos {

    public enum SearchExecutionStage {
        REQUEST_VALIDATION,
        QUERY_PARSING,
        QUERY_COMPLEXITY_ANALYSIS,
        DATABASE_QUERY,
        OPENSEARCH_EXECUTION,
        REDIS_CACHE_ACCESS,
        RESULT_ENRICHMENT,
        RANKING_AND_SCORING,
        EXPLANATION_GENERATION,
        RESPONSE_SERIALIZATION,
        TOTAL_REQUEST
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StageTimingDto {
        private String stageName;
        private SearchExecutionStage stageCategory;
        private long durationNanos;
        private double durationMs;
        private String details;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchPerformanceProfileDto {
        private String profileId;
        private String correlationId;
        private String queryFingerprint;
        private String domain;
        private int totalResults;
        private LocalDateTime timestamp;
        private double totalDurationMs;
        private Map<String, Double> dependencyBreakdown;
        private List<StageTimingDto> stageTimings;
        private boolean slowOperationDetected;
        private String slowReason;
        private String serverTimingHeader;
        private List<OptimizationFindingDto> optimizationFindings;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchLatencyMetricsSummaryDto {
        private long totalRequests;
        private double p50Ms;
        private double p75Ms;
        private double p90Ms;
        private double p95Ms;
        private double p99Ms;
        private double avgMs;
        private double maxMs;
        private long errorCount;
        private double throughputQps;
        private Map<String, Map<String, Double>> dependencyPercentiles;
        private double cacheHitRatio;
        private LocalDateTime calculatedAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QueryComplexityAnalysisDto {
        private String query;
        private int complexityScore;
        private int maxAstDepth;
        private int termCount;
        private int wildcardCount;
        private int disjunctionCount;
        private boolean isPathological;
        private String warningMessage;
        private String recommendedQuery;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptimizationFindingDto {
        private String findingId;
        private String severity; // INFO, WARNING, CRITICAL
        private String category;
        private String title;
        private String observedIssue;
        private String measuredValue;
        private String potentialImpact;
        private String recommendation;
        private String verificationMethod;
        private String status; // IDENTIFIED, OPTIMIZED, VERIFIED
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchBenchmarkResultDto {
        private String workloadName;
        private double baselineAvgMs;
        private double optimizedAvgMs;
        private double baselineP95Ms;
        private double optimizedP95Ms;
        private double improvementPercentage;
        private int dbQueriesBefore;
        private int dbQueriesAfter;
        private String status;
        private String notes;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchProfilingConfigDto {
        private boolean profilingEnabled;
        private double samplingRate;
        private long slowQueryThresholdMs;
        private int maxAstDepth;
        private int maxTerms;
        private boolean serverTimingHeaderEnabled;
    }
}

