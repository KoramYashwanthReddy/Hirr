package com.hyrrapp.modules.search.ranking.explain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Data Transfer Objects for HUSP Module 80: Search Ranking Explainability and Decision Transparency.
 */
public class SearchRankingExplainabilityDtos {

    public enum RankingFactorCategory {
        TEXT_RELEVANCE,
        RECRUITMENT_MATCHING,
        PERSONALIZATION,
        BUSINESS_BOOST,
        RECENCY
    }

    public enum ExplanationStatus {
        COMPLETE,
        PARTIAL,
        UNAVAILABLE
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingExplanationRequest {
        private String searchExecutionId;
        private String query;
        private String entityType;
        private Long entityId;
        private String entityName;
        private Integer rankingPosition;
        private Double rawScore;
        private List<String> skills;
        private Double experienceYears;
        private String location;
        private Boolean personalizationActive;
        private Map<String, Object> metadata;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingFactorContributionDto {
        private String factorName;
        private RankingFactorCategory category;
        private Boolean applied;
        private Double contributionValue;
        private Boolean isNumerical;
        private String qualitativeContribution;
        private String evidenceSource;
        private String evidenceText;
        private List<String> matchedCriteria;
        private List<String> missingCriteria;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingDecisionTraceDto {
        private Integer rankingPosition;
        private Double finalScore;
        private String scoreScale;
        private String tieBreakingRule;
        private String configurationVersion;
        private Boolean personalizationApplied;
        private String eligibilityStatus;
        private String comparisonContext;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingExplanationResponse {
        private String searchExecutionId;
        private String entityType;
        private Long entityId;
        private String entityName;
        private Integer rankingPosition;
        private Double finalScore;
        private ExplanationStatus explanationStatus;
        private RankingDecisionTraceDto decisionTrace;
        private List<RankingFactorContributionDto> factorContributions;
        private List<String> matchedCriteriaSummary;
        private List<String> missingCriteriaSummary;
        private String narrativeExplanation;
        private String generatedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingExplanationBatchRequest {
        private String query;
        private String searchExecutionId;
        private List<RankingExplanationRequest> items;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingExplanationBatchResponse {
        private String query;
        private int totalExplained;
        private List<RankingExplanationResponse> explanations;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RankingExplainabilityConfigDto {
        private String configurationVersion;
        private String activePolicyId;
        private List<String> supportedFactors;
        private Map<String, Double> standardWeights;
        private Boolean personalizationBoostsSupported;
        private String disclaimer;
    }
}

