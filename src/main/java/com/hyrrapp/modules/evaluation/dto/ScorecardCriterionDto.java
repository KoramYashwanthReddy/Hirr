package com.hyrrapp.modules.evaluation.dto;

import com.hyrrapp.modules.evaluation.entity.CompetencyCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScorecardCriterionDto {
    private Long id;

    @NotNull(message = "Competency category is required")
    private CompetencyCategory category;

    @NotBlank(message = "Criterion name is required")
    private String name;

    private String description;

    @Builder.Default
    private Integer ratingScaleMin = 1;

    @Builder.Default
    private Integer ratingScaleMax = 5;

    private String evaluationGuidance;

    @Builder.Default
    private Boolean isRequired = true;

    @Builder.Default
    private Boolean requiresWrittenEvidence = false;

    @Builder.Default
    private Integer minEvidenceLength = 0;

    @Builder.Default
    private Integer sequenceOrder = 0;

    @Builder.Default
    private BigDecimal weight = new BigDecimal("1.00");
}

