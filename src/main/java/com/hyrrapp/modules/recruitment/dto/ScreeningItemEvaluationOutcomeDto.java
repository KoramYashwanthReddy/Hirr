package com.hyrrapp.modules.recruitment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recruitment.enums.CriterionRuleType;
import com.hyrrapp.modules.recruitment.enums.EvaluationOutcome;
import com.hyrrapp.modules.recruitment.enums.ScreeningCriterionCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Detailed outcome for an individual screening criterion evaluation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ScreeningItemEvaluationOutcomeDto {

    private Long criterionItemId;
    private String criterionName;
    private ScreeningCriterionCategory category;
    private CriterionRuleType ruleType;
    private Boolean isRequired;
    private Integer weight;
    private EvaluationOutcome status;
    private Integer score;
    private Double percentageScore;
    private String reasonCode;
    private String explanation;
    private String candidateValue;
    private String expectedValue;
    private Boolean missingData;
}

