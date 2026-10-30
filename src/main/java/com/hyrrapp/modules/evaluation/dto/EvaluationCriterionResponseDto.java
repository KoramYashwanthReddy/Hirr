package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.evaluation.entity.CompetencyCategory;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationCriterionResponseDto {
    private Long criterionId;
    private String criterionName;
    private CompetencyCategory category;
    private Integer score;
    private String evidence;
    private String strengths;
    private String concerns;
}

