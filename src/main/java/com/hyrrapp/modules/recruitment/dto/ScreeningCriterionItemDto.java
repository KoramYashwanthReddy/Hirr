package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.CriterionRuleType;
import com.hyrrapp.modules.recruitment.enums.ScreeningCriterionCategory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScreeningCriterionItemDto {

    private Long id;

    @NotBlank(message = "Criterion name is required")
    private String name;

    @NotNull(message = "Criterion category is required")
    private ScreeningCriterionCategory category;

    private String description;

    private String evaluationInstructions;

    @Builder.Default
    private Boolean isRequired = false;

    @Min(value = 1, message = "Weight must be at least 1")
    @Max(value = 100, message = "Weight cannot exceed 100")
    @Builder.Default
    private Integer weight = 20;

    @Min(value = 1, message = "Min score must be at least 1")
    @Builder.Default
    private Integer minScore = 1;

    @Min(value = 1, message = "Max score must be at least 1")
    @Builder.Default
    private Integer maxScore = 5;

    @Builder.Default
    private CriterionRuleType ruleType = CriterionRuleType.RATING_SCALE;

    @Builder.Default
    private Integer displayOrder = 0;
}
