package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurveyOptionDto {
    private String optionId;
    private String questionId;
    private String optionCode;
    private String optionLabel;
    private Double scoreValue;
    private Integer displayOrder;
}

