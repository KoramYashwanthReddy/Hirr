package com.hyrrapp.modules.support.experience.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateQuestionRequest {

    @NotBlank(message = "questionText is required")
    private String questionText;

    @NotBlank(message = "questionType is required")
    private String questionType; // CSAT_RATING, CUSTOMER_EFFORT_RATING, SINGLE_CHOICE, YES_NO, OPTIONAL_TEXT, NUMERIC_RATING

    private String dimension; // OVERALL_SATISFACTION, RESOLUTION_SATISFACTION, COMMUNICATION_SATISFACTION, EASE_OF_GETTING_HELP, SOLUTION_CONFIDENCE

    private String responseScale; // FIVE_POINT, SEVEN_POINT, NUMERIC_10

    private Integer scaleMin;

    private Integer scaleMax;

    private String scaleLowLabel;

    private String scaleHighLabel;

    private String scaleDirection; // HIGHER_IS_EASIER, HIGHER_IS_MORE_EFFORT

    private Boolean requiredFlag;

    private Integer displayOrder;

    private String optionsJson;

    private List<OptionInput> options;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptionInput {
        private String optionCode;
        private String optionLabel;
        private Double scoreValue;
        private Integer displayOrder;
    }
}

