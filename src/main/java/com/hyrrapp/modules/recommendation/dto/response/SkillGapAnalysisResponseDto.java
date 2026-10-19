package com.hyrrapp.modules.recommendation.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.dto.CareerGrowthRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Unified response payload for personalized skills gap, career readiness, and learning recommendations.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SkillGapAnalysisResponseDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String targetRole;

    @Builder.Default
    private List<String> availableTargetRoles = new ArrayList<>();

    private Double readinessScore; // 0.0 - 100.0
    private String readinessLevel; // READY_FOR_TARGET_ROLE, MODERATELY_PREPARED, DEVELOPING_SKILLS, INSUFFICIENT_DATA
    private Double requiredSkillsCoverage; // 0.0 - 100.0
    private Double preferredSkillsCoverage; // 0.0 - 100.0

    private int matchedSkillsCount;
    private int missingSkillsCount;
    private int totalTargetSkillsCount;
    private int totalMatchingJobsAnalyzed;
    private boolean insufficientData;

    @Builder.Default
    private List<CareerReadinessDimensionDto> dimensionScores = new ArrayList<>();

    private String explanation;

    @Builder.Default
    private List<SkillGapDetailDto> skills = new ArrayList<>();

    @Builder.Default
    private List<SkillGapRecommendationDto> recommendedSkills = new ArrayList<>();

    @Builder.Default
    private List<CareerGrowthRecommendationDto> careerGrowthActions = new ArrayList<>();

    private LocalDateTime calculatedAt;
}
