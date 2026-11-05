package com.hyrrapp.modules.search.zeroresult;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * Data Transfer Objects for HUSP Module 78 — Zero-Result Recovery and Alternative Query Recommendations.
 */
public class SearchZeroResultDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecoveryAnalysisRequest implements Serializable {
        private String query;
        @Builder.Default
        private String domain = "JOB";
        @Builder.Default
        private int totalResults = 0;
        private boolean isError;
        private String errorMessage;
        private Map<String, Object> activeFilters;
        @Builder.Default
        private Integer lowResultThreshold = 3;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RecoveryRecommendationDto implements Serializable {
        private String recommendationId;
        private RecoveryCategory category;
        private String title;
        private String description;
        private String originalCondition;
        private String proposedCondition;
        private String proposedQuery;
        private Map<String, Object> proposedFilters;
        private String rationale;
        private int priority; // 1 = highest
        private String estimatedImpact;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RecoveryAnalysisResponse implements Serializable {
        private String originalQuery;
        private String domain;
        private int totalResults;
        private ZeroResultClassification classification;
        private boolean isRecoveryAvailable;
        private List<RecoveryRecommendationDto> recommendations;
        private int totalRecommendations;
        private String explanation;
        private long analysisDurationMs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecoveryPreviewRequest implements Serializable {
        private String originalQuery;
        private String proposedQuery;
        private Map<String, Object> originalFilters;
        private Map<String, Object> proposedFilters;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class QueryConditionDiffDto implements Serializable {
        private String conditionKey;
        private String changeType; // MODIFIED, ADDED, REMOVED, UNCHANGED
        private String originalValue;
        private String proposedValue;
        private String explanation;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RecoveryPreviewResponse implements Serializable {
        private String originalQuery;
        private String proposedQuery;
        private List<QueryConditionDiffDto> diffs;
        private int unchangedConditionsCount;
        private int changedConditionsCount;
        private boolean safeToExecute;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecordRecoveryActionRequest implements Serializable {
        private String originalQuery;
        private String domain;
        private int resultCount;
        private String classification;
        private String selectedRecommendationId;
        private String selectedCategory;
        private String appliedQuery;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ZeroResultRecoveryConfig implements Serializable {
        @Builder.Default
        private int lowResultThreshold = 3;
        @Builder.Default
        private int maxRecommendations = 5;
        @Builder.Default
        private boolean skillRelaxationEnabled = true;
        @Builder.Default
        private boolean locationExpansionEnabled = true;
        @Builder.Default
        private boolean experienceBroadeningEnabled = true;
        @Builder.Default
        private boolean booleanSimplificationEnabled = true;
        @Builder.Default
        private boolean nlpRefinementEnabled = true;
    }
}

