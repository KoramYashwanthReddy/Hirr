package com.hyrrapp.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SkillGapAnalysisResponseDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private String targetRole;
    private Double careerReadinessScore; // 0.0 - 100.0
    private String readinessLevel;       // READY, ADVANCING, DEVELOPING, EARLY_CAREER

    @Builder.Default
    private List<String> currentSkills = new ArrayList<>();

    @Builder.Default
    private List<String> missingCriticalSkills = new ArrayList<>();

    @Builder.Default
    private List<String> recommendedNextSkills = new ArrayList<>();

    @Builder.Default
    private List<String> keyStrengths = new ArrayList<>();

    private String advice;
}
