package com.hyrrapp.modules.recommendation.explainability.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Complete explainable match evaluation result for Module 18.
 * Provides transparent, deterministic reconciliation of candidate information against job requirements.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExplainableMatchResultDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long matchId;
    private Long candidateId;
    private Long jobId;
    private String jobTitle;
    private String companyName;

    private Double score; // 0.0 - 100.0
    private String compatibilityLevel; // EXCELLENT_MATCH, STRONG_MATCH, MODERATE_MATCH, DEVELOPING_FIT, INSUFFICIENT_DATA
    private String scoringRuleVersion; // e.g. "v18.1.0"
    private String dataCompleteness; // COMPLETE, PROVISIONAL, INSUFFICIENT_DATA
    private boolean isProvisional;

    @Builder.Default
    private List<ExplainableDimensionDto> dimensions = new ArrayList<>();

    @Builder.Default
    private List<RequirementEvaluationDto> requirements = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    @Builder.Default
    private List<String> keyStrengths = new ArrayList<>();

    @Builder.Default
    private List<String> gapsToAddress = new ArrayList<>();

    private String summaryExplanation;
    private String scoreInterpretation;
    private LocalDateTime calculatedAt;
    private boolean isStale;
}

