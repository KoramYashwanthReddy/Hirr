package com.hyrrapp.modules.search.ranking.experiment.dto;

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
 * Data Transfer Objects for HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management.
 */
public class SearchRankingExperimentDtos {

    public enum RankingConfigStatus {
        DRAFT,
        VALIDATING,
        ACTIVE,
        DEPRECATED,
        ROLLED_BACK,
        ARCHIVED
    }

    public enum ExperimentStatus {
        DRAFT,
        VALIDATING,
        READY,
        APPROVED,
        SCHEDULED,
        RUNNING,
        PAUSED,
        COMPLETED,
        FAILED,
        CANCELLED,
        ROLLED_BACK
    }

    public enum AssignmentStrategy {
        DETERMINISTIC_USER_HASH,
        DETERMINISTIC_TENANT_HASH,
        PERCENTAGE_ALLOCATION,
        EVALUATION_DATASET_ONLY
    }

    public enum EvaluationOutcome {
        SUCCEEDED,
        FAILED,
        INSUFFICIENT_DATA
    }

    public enum PromotionRecommendation {
        PROMOTE,
        EXTEND_EXPERIMENT,
        ROLL_BACK,
        REVISE_CONFIG
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RankingConfigurationDto implements Serializable {
        private String configId;
        private String version;
        private String name;
        private String description;
        private RankingConfigStatus status;

        // Core Ranking Factor Weights (Summing to 1.0)
        private Map<String, Double> factorWeights;

        // Ranking & Tie-breaking Rules
        private Map<String, Object> rules;

        // Business Boosts & Coefficients
        private Map<String, Double> boostConfigs;

        // Lineage & Metadata
        private String parentConfigVersion;
        private String createdBy;
        private String approvedBy;
        private LocalDateTime createdAt;
        private LocalDateTime activatedAt;
        private String activationNotes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RankingConfigurationValidationDto implements Serializable {
        private boolean valid;
        private double totalWeight;
        private List<String> violations;
        private List<String> warnings;
        private LocalDateTime validatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ConfigurationComparisonDto implements Serializable {
        private String baseVersion;
        private String targetVersion;
        private boolean compatible;
        private Map<String, Double> weightDifferences;
        private Map<String, String> ruleDifferences;
        private Map<String, Double> boostDifferences;
        private List<String> structuralChanges;
        private LocalDateTime comparedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SuccessCriteriaDto implements Serializable {
        private double minNdcgDeltaPercent;          // e.g. +2.0%
        private double minMrrDeltaPercent;           // e.g. +1.0%
        private double minPrecisionDeltaPercent;     // e.g. +1.5%
        private double maxLatencyIncreaseMs;         // e.g. <= 15.0ms
        private double maxZeroResultIncreasePercent; // e.g. <= +0.5%
        private double minRankingConsistencyScore;   // e.g. >= 95.0%
        private int minSampleSize;                  // e.g. >= 10 queries
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CriterionEvaluationDto implements Serializable {
        private String criterionName;
        private double threshold;
        private double observedValue;
        private boolean passed;
        private String details;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ExperimentEvaluationResultDto implements Serializable {
        private String evaluationId;
        private String experimentId;
        private EvaluationOutcome outcome;
        private PromotionRecommendation recommendation;
        private int sampleSize;
        private String datasetVersion;

        // Baseline Metrics
        private double baselinePrecisionAt10;
        private double baselineRecallAt10;
        private double baselineMrr;
        private double baselineNdcgAt10;
        private double baselineAvgLatencyMs;
        private double baselineP95LatencyMs;
        private double baselineErrorRate;

        // Experimental Metrics
        private double experimentalPrecisionAt10;
        private double experimentalRecallAt10;
        private double experimentalMrr;
        private double experimentalNdcgAt10;
        private double experimentalAvgLatencyMs;
        private double experimentalP95LatencyMs;
        private double experimentalErrorRate;

        // Deltas
        private double precisionDeltaPercent;
        private double recallDeltaPercent;
        private double mrrDeltaPercent;
        private double ndcgDeltaPercent;
        private double latencyDeltaMs;
        private double errorRateDeltaPercent;

        private double rankingConsistencyScore;
        private List<CriterionEvaluationDto> criteriaEvaluations;
        private String evaluationNarrative;
        private LocalDateTime evaluatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RankingExperimentDto implements Serializable {
        private String experimentId;
        private String name;
        private String objective;
        private String description;
        private ExperimentStatus status;

        private String baselineConfigVersion;
        private String experimentalConfigVersion;

        private String targetCategory;               // ALL, PEOPLE, JOB, SKILL
        private String evaluationDatasetVersion;      // e.g. eval_v2026_q4
        private AssignmentStrategy assignmentStrategy;
        private int allocationPercentage;            // 0 - 100

        private SuccessCriteriaDto successCriteria;
        private ExperimentEvaluationResultDto evaluationResult;

        private String owner;
        private String approvedBy;
        private String approvalNotes;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private LocalDateTime createdAt;
        private LocalDateTime completedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ExperimentAssignmentResultDto implements Serializable {
        private String experimentId;
        private String assignedConfigVersion;
        private boolean isExperimental;
        private AssignmentStrategy strategy;
        private Long actorId;
        private Long tenantId;
        private LocalDateTime assignedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RollbackRequestDto implements Serializable {
        private String targetVersion;
        private String reason;
        private String requestedBy;
        private boolean forceWithoutApproval;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RollbackRecordDto implements Serializable {
        private String rollbackId;
        private String previousVersion;
        private String restoredVersion;
        private String reason;
        private String operator;
        private String status;                       // SUCCESS, FAILED
        private String verificationDetails;
        private LocalDateTime timestamp;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RankingExperimentOverviewDto implements Serializable {
        private RankingConfigurationDto activeConfiguration;
        private int totalConfigurations;
        private int activeExperimentsCount;
        private int completedExperimentsCount;
        private int totalRollbacksCount;
        private String systemHealthStatus;
        private RollbackRecordDto lastRollback;
        private List<String> availableRollbackTargets;
        private LocalDateTime telemetryTimestamp;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RankingAuditRecordDto implements Serializable {
        private String auditId;
        private String action;                       // CONFIG_CREATED, CONFIG_ACTIVATED, EXPERIMENT_STARTED, EXPERIMENT_COMPLETED, CONFIG_PROMOTED, ROLLBACK_EXECUTED
        private String entityType;                   // CONFIGURATION, EXPERIMENT, ROLLBACK
        private String entityId;
        private String version;
        private String operator;
        private String notes;
        private LocalDateTime timestamp;
    }
}

