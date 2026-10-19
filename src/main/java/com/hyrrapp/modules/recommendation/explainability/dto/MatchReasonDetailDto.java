package com.hyrrapp.modules.recommendation.explainability.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Deep-dive explanation detail for candidate-to-job matches and recruiter evaluations.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MatchReasonDetailDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private String jobTitle;
    private String companyName;

    private Long candidateId;
    private String candidateName;

    private Double overallCompatibilityScore;
    private String compatibilityLevel;

    @Builder.Default
    private List<ExplanationFactorDto> dimensions = new ArrayList<>();

    @Builder.Default
    private List<String> keyStrengths = new ArrayList<>();

    @Builder.Default
    private List<String> developmentOpportunities = new ArrayList<>();

    private String actionableRecommendation;
    private boolean candidateProfilePrivate;
}
