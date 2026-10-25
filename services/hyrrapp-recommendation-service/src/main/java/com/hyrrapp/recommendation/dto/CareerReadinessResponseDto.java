package com.hyrrapp.recommendation.dto;

import com.hyrrapp.recommendation.enums.ReadinessLevel;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareerReadinessResponseDto {

    private Long candidateId;
    private String targetRole;
    private Long jobId;
    private Double overallReadinessScore;
    private ReadinessLevel readinessLevel;
    private Double requiredSkillCoverage;
    private Double preferredSkillCoverage;
    private Double proficiencyAlignment;
    private Double experienceAlignment;
    private int totalSkillsEvaluated;
    private int matchedSkillsCount;
    private int missingSkillsCount;
    private List<String> topStrengths;
    private List<String> highPriorityGaps;
    private String transparentFormula;
    private String actionableAdvice;
    private String algorithmVersion;
    private LocalDateTime evaluatedAt;
}
