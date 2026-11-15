package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurveyQuestionDto {
    private String questionId;
    private String surveyId;
    private String questionText;
    private String questionType;
    private String dimension;
    private String responseScale;
    private Integer scaleMin;
    private Integer scaleMax;
    private String scaleLowLabel;
    private String scaleHighLabel;
    private String scaleDirection;
    private Boolean requiredFlag;
    private Integer displayOrder;
    private String optionsJson;
    private List<SurveyOptionDto> options;
}

