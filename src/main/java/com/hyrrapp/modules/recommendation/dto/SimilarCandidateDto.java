package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.dto.response.CareerReadinessDimensionDto;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO representing a candidate recommended based on professional similarity to a reference candidate (Module 18).
 * Note: Similarity between candidates is explicitly distinct from candidate-to-job compatibility.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SimilarCandidateDto extends BaseRecommendationDto {

    private Long candidateId;
    private String fullName;
    private String headline;
    private String location;
    private String avatarUrl;
    private Double yearsOfExperience;
    private String experienceSummary;

    private Long referenceCandidateId;
    private String referenceCandidateName;

    /**
     * Similarity score between 0.0 and 100.0%.
     */
    private Double similarityScore;

    /**
     * Tier: HIGH_SIMILARITY, MODERATE_SIMILARITY, EMERGING_SIMILARITY, LOW_SIMILARITY.
     */
    private String similarityLevel;

    /**
     * Explicit indicator: always "SIMILARITY" to avoid confusing with job compatibility.
     */
    @Builder.Default
    private String scoreType = "SIMILARITY";

    @Builder.Default
    private List<String> sharedSkills = new ArrayList<>();

    private Integer sharedSkillsCount;

    @Builder.Default
    private List<String> distinctSkills = new ArrayList<>();

    private Double experienceTenureDiff;

    @Builder.Default
    private List<CareerReadinessDimensionDto> dimensionBreakdown = new ArrayList<>();

    private String similarityExplanation;
    private Boolean hasApplied;
    private String currentStage;
}
